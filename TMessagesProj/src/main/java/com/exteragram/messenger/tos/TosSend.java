/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos;

import android.os.SystemClock;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

/**
 * Outgoing message tweaks of the ghost mode: silent delivery and sending through the scheduled
 * queue, so the message leaves while the account is not marked online.
 */
public final class TosSend {

    /** Delay of a scheduled send, in seconds, before the upload time is added. */
    private static final int BASE_DELAY = 12;

    private static volatile long suppressScheduledUntil;

    private TosSend() {
    }

    public static void prepare(int account, SendMessagesHelper.SendMessageParams params) {
        if (params == null) {
            return;
        }
        final int silence = TosConfig.sendSilence(account);
        if (silence == 1 || (silence == 2 && TosConfig.ghostEnabled(account))) {
            params.notify = false;
        }
        if (params.scheduleDate == 0 && TosConfig.useSchedule(account)
                && !DialogObject.isEncryptedDialog(params.peer)) {
            params.scheduleDate = ConnectionsManager.getInstance(account).getCurrentTime() + delay(params);
            suppressScheduledUntil = SystemClock.elapsedRealtime() + 1000;
        }
    }

    /** True right after we scheduled a message ourselves: the scheduled screen must not pop up. */
    public static boolean suppressScheduled() {
        return SystemClock.elapsedRealtime() < suppressScheduledUntil;
    }

    private static int delay(SendMessagesHelper.SendMessageParams params) {
        return BASE_DELAY + uploadSeconds(sizeOf(params.photo)) + uploadSeconds(params.document == null ? 0 : params.document.size);
    }

    private static long sizeOf(TLRPC.TL_photo photo) {
        long size = 0;
        if (photo == null) {
            return 0;
        }
        for (int i = 0; i < photo.sizes.size(); i++) {
            TLRPC.PhotoSize photoSize = photo.sizes.get(i);
            if (photoSize != null && photoSize.size > size) {
                size = photoSize.size;
            }
        }
        return size;
    }

    private static int uploadSeconds(long bytes) {
        if (bytes <= 0) {
            return 0;
        }
        return Math.max(6, (int) Math.ceil((bytes / 1024.0 / 1024.0) * 4.5));
    }
}
