package com.nivaraone.nurse.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.Constants;

import java.util.HashMap;
import java.util.Map;

public class NivaraFirebaseMessagingService extends FirebaseMessagingService {

    private static final String TAG = "FCMService";

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        Log.d(TAG, "FCM message received from: " + remoteMessage.getFrom());

        String title = "Nivaraone Nurse";
        String body = "You have a new update";
        String orderId = null;

        // Priority 1: Use Notification payload if it exists
        if (remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
            body = remoteMessage.getNotification().getBody();
            Log.d(TAG, "Message Notification Payload: " + title + " - " + body);
        }

        // Priority 2: Override with Data payload if it contains title/body
        if (remoteMessage.getData().size() > 0) {
            Log.d(TAG, "Message data payload: " + remoteMessage.getData());
            if (remoteMessage.getData().containsKey("title")) {
                title = remoteMessage.getData().get("title");
            }
            if (remoteMessage.getData().containsKey("body")) {
                body = remoteMessage.getData().get("body");
            }
            if (remoteMessage.getData().containsKey("message")) {
                body = remoteMessage.getData().get("message");
            }
            orderId = remoteMessage.getData().get("orderId");
        }

        // Only send notification if there is actual content
        if (title != null && body != null) {
            sendNotification(title, body, orderId);
        }
    }

    @Override
    public void onNewToken(String token) {
        super.onNewToken(token);
        Log.d(TAG, "New FCM token: " + token);
        saveTokenToFirestore(token);
    }

    private void saveTokenToFirestore(String token) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String nurseId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_FCM_TOKEN, token);

        FirebaseFirestore.getInstance()
                .collection(Constants.COLLECTION_NURSES)
                .document(nurseId)
                .update(update)
                .addOnFailureListener(e -> Log.e(TAG, "Failed to save FCM token", e));
    }

    private Bitmap getBitmapFromDrawable(int resId) {
        try {
            android.graphics.drawable.Drawable drawable = ContextCompat.getDrawable(this, resId);
            if (drawable == null) return null;
            if (drawable instanceof android.graphics.drawable.BitmapDrawable) {
                return ((android.graphics.drawable.BitmapDrawable) drawable).getBitmap();
            }
            int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 128;
            int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 128;
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    private void sendNotification(String title, String body, String orderId) {
        createNotificationChannel();

        Intent intent = new Intent(this, MainActivity.class);
        if (orderId != null) {
            intent.putExtra(Constants.EXTRA_ORDER_ID, orderId);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        Bitmap largeIcon = getBitmapFromDrawable(R.mipmap.ic_launcher);
        if (largeIcon == null) {
            largeIcon = getBitmapFromDrawable(R.drawable.care_logo);
        }

        NotificationCompat.Builder notificationBuilder =
                new NotificationCompat.Builder(this, Constants.CHANNEL_ID_ORDERS)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setLargeIcon(largeIcon)
                        .setColor(ContextCompat.getColor(this, R.color.primary_blue))
                        .setContentTitle(title)
                        .setContentText(body)
                        .setAutoCancel(true)
                        .setSound(defaultSoundUri)
                        .setVibrate(new long[]{0, 500, 200, 500})
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(pendingIntent);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

        if (notificationManager != null) {
            notificationManager.notify(Constants.NOTIF_ID_NEW_ORDER, notificationBuilder.build());
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    Constants.CHANNEL_ID_ORDERS,
                    getString(R.string.channel_name),
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(getString(R.string.channel_desc));
            channel.enableVibration(true);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }
}
