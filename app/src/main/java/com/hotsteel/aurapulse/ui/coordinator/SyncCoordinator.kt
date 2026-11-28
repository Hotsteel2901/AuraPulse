package com.hotsteel.aurapulse.ui.coordinator

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.hotsteel.aurapulse.BuildConfig
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.ErrorFormatter
import com.hotsteel.aurapulse.data.github.AuthState
import com.hotsteel.aurapulse.data.github.DeviceTokenResult
import com.hotsteel.aurapulse.data.github.GistSync
import com.hotsteel.aurapulse.data.github.GitHubAccount
import com.hotsteel.aurapulse.data.github.GitHubException
import com.hotsteel.aurapulse.data.github.SyncState
import com.hotsteel.aurapulse.data.library.PlaylistEntity
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.DeviceFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates GitHub authentication (PAT & OAuth Device Flow), Gist library
 * backup/restore, playlist publishing, and local JSON backup export/import.
 */
class SyncCoordinator(
  private val application: Application,
  private val scope: CoroutineScope,
  private val account: GitHubAccount,
  private val gist: GistSync,
  private val tracks: StateFlow<List<TrackEntity>>,
  private val playlists: StateFlow<List<PlaylistEntity>>,
  private val onNotify: (Int, Array<out Any>) -> Unit,
) {
  val auth: StateFlow<AuthState> = account.state

  private val mutableSync = MutableStateFlow(gist.state())
  val sync: StateFlow<SyncState> = mutableSync.asStateFlow()

  private val mutableSyncBusy = MutableStateFlow(false)
  val syncBusy: StateFlow<Boolean> = mutableSyncBusy.asStateFlow()

  private val mutableDeviceFlow = MutableStateFlow<DeviceFlow?>(null)
  val deviceFlow: StateFlow<DeviceFlow?> = mutableDeviceFlow.asStateFlow()

  private var deviceJob: Job? = null

  fun signIn(token: String) = scope.launch {
    try {
      val session = account.signIn(token)
      onNotify(R.string.account_signed_in, arrayOf(session.user.login))
      refreshSyncState()
    } catch (e: CancellationException) {
      throw e
    } catch (e: GitHubException) {
      val resId = if (e.isUnauthorized) R.string.account_token_invalid else R.string.action_failed
      onNotify(resId, arrayOf(ErrorFormatter.safeMessage(e)))
    } catch (e: Exception) {
      onNotify(R.string.action_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    }
  }

  fun startDeviceFlow() {
    if (BuildConfig.GITHUB_CLIENT_ID.isBlank()) {
      onNotify(R.string.account_client_missing, emptyArray())
      return
    }
    deviceJob?.cancel()
    deviceJob = scope.launch {
      try {
        val code = account.api().requestDeviceCode(BuildConfig.GITHUB_CLIENT_ID, GitHubAccount.SCOPES)
        mutableDeviceFlow.value = DeviceFlow(code)
        val token = account.api().awaitDeviceToken(BuildConfig.GITHUB_CLIENT_ID, code) { result ->
          if (result is DeviceTokenResult.SlowDown) mutableDeviceFlow.update { it?.copy(waiting = true) }
        }
        val session = account.signIn(token)
        mutableDeviceFlow.value = null
        onNotify(R.string.account_signed_in, arrayOf(session.user.login))
        refreshSyncState()
      } catch (e: CancellationException) {
        mutableDeviceFlow.value = null
        throw e
      } catch (e: Exception) {
        mutableDeviceFlow.value = null
        onNotify(R.string.action_failed, arrayOf(ErrorFormatter.safeMessage(e)))
      }
    }
  }

  fun cancelDeviceFlow() {
    deviceJob?.cancel()
    mutableDeviceFlow.value = null
  }

  fun signOut() {
    account.signOut()
    onNotify(R.string.account_signed_out, emptyArray())
  }

  fun refreshSyncState() {
    scope.launch {
      mutableSync.value = runCatching { gist.check() }.getOrDefault(gist.state())
    }
  }

  fun pushBackup() = scope.launch {
    if (account.session == null) {
      onNotify(R.string.sync_needs_account, emptyArray())
      return@launch
    }
    mutableSyncBusy.value = true
    try {
      val result = gist.push()
      mutableSync.value = gist.state()
      onNotify(R.string.sync_push_done, arrayOf(result.tracks, result.playlists))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onNotify(R.string.sync_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    } finally {
      mutableSyncBusy.value = false
    }
  }

  fun pullBackup() = scope.launch {
    if (account.session == null) {
      onNotify(R.string.sync_needs_account, emptyArray())
      return@launch
    }
    mutableSyncBusy.value = true
    try {
      val result = gist.pull()
      mutableSync.value = gist.state()
      onNotify(R.string.sync_pull_done, arrayOf(result.tracks, result.playlists))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onNotify(R.string.sync_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    } finally {
      mutableSyncBusy.value = false
    }
  }

  fun publishPlaylist(playlist: PlaylistEntity, public: Boolean) = scope.launch {
    mutableSyncBusy.value = true
    try {
      val url = gist.publishPlaylist(playlist, tracks.value, public, Build.MODEL)
      onNotify(R.string.sync_published, emptyArray())
      application.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onNotify(R.string.sync_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    } finally {
      mutableSyncBusy.value = false
    }
  }

  fun exportBackup(uri: Uri) = scope.launch {
    try {
      val json = gist.exportJson()
      application.contentResolver.openOutputStream(uri)?.use { output ->
        output.write(json.toByteArray(Charsets.UTF_8))
      } ?: error("cannot write")
      onNotify(R.string.sync_push_done, arrayOf(tracks.value.size, playlists.value.size))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onNotify(R.string.action_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    }
  }

  fun importBackup(uri: Uri) = scope.launch {
    try {
      val json = application.contentResolver.openInputStream(uri)?.use { input ->
        input.readBytes().toString(Charsets.UTF_8)
      } ?: error("cannot read")
      val result = gist.importJson(json, uri.toString())
      onNotify(R.string.sync_pull_done, arrayOf(result.tracks, result.playlists))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      onNotify(R.string.action_failed, arrayOf(ErrorFormatter.safeMessage(e)))
    }
  }
}
