package com.pocketmartian.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.pocketmartian.app.data.share.IncomingShareRepository
import com.pocketmartian.app.data.share.toIncomingShare
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Takes what other apps share, puts it in the share inbox, and brings the app forward.
 * It has no screen of its own.
 *
 * Shares used to go to [MainActivity] itself. With the app already running, a share from
 * the screenshot overlay started a second one, whose hidden twin took the screenshot from
 * the inbox. Making MainActivity singleTask cured that but closed whatever was open above
 * it: leaving a document scan for a moment and coming back by the launcher icon threw the
 * camera, and the scan, away. With shares landing here, MainActivity is only ever opened
 * as the launcher opens it, so there is one of it and nothing above it is closed.
 */
@AndroidEntryPoint
class ShareActivity : ComponentActivity() {
    @Inject lateinit var incomingShareRepository: IncomingShareRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Images are copied here, while this activity still holds the right to read them.
        intent?.toIncomingShare(this)?.let(incomingShareRepository::offer)
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }
}
