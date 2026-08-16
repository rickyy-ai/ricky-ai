package com.rickyy.voiceassistant;

import android.Manifest;
import android.app.Activity;
import android.app.SearchManager;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AppActionManager {

    private static final String TAG = "AppActionManager";

    private final Context context;
    private final PackageManager packageManager;

    public AppActionManager(Context context) {
        this.context = context;
        this.packageManager = context.getPackageManager();
    }

    private boolean canLaunchActivityNow() {
        if (context instanceof Activity) {
            return true;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return true;
        }

        boolean overlayAllowed =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && Settings.canDrawOverlays(context);

        if (!overlayAllowed) {
            Log.e(
                    TAG,
                    "Background activity launch blocked locally: "
                            + "Display over other apps permission is OFF"
            );
        }

        return overlayAllowed;
    }

    // ---------------------------------------------------------
    // OPEN APP USING PACKAGE NAME
    // ---------------------------------------------------------

    public boolean openApp(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return false;
        }

        if (!canLaunchActivityNow()) {
            Log.e(TAG, "Background activity launch permission missing");
            return false;
        }

        try {
            Intent launchIntent =
                    packageManager.getLaunchIntentForPackage(packageName);

            if (launchIntent == null) {
                launchIntent = findLauncherIntent(packageName);
            }

            if (launchIntent == null) {
                Log.e(TAG, "Launcher not found: " + packageName);
                return false;
            }

            launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
                            | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            );

            addNewTaskFlagIfRequired(launchIntent);
            Log.i(TAG, "Launching package from assistant: " + packageName);
            context.startActivity(launchIntent);
            Log.i(TAG, "startActivity requested for: " + packageName);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to open: " + packageName, exception);
            return false;
        }
    }

    private Intent findLauncherIntent(String packageName) {
        try {
            Intent queryIntent = new Intent(Intent.ACTION_MAIN);
            queryIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            queryIntent.setPackage(packageName);

            List<ResolveInfo> results =
                    packageManager.queryIntentActivities(
                            queryIntent,
                            PackageManager.MATCH_DEFAULT_ONLY
                    );

            if (results == null || results.isEmpty()) {
                return null;
            }

            ResolveInfo info = results.get(0);

            ComponentName componentName = new ComponentName(
                    info.activityInfo.packageName,
                    info.activityInfo.name
            );

            Intent explicitIntent = new Intent(Intent.ACTION_MAIN);
            explicitIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            explicitIntent.setComponent(componentName);

            return explicitIntent;

        } catch (Exception exception) {
            Log.e(TAG, "Launcher search failed", exception);
            return null;
        }
    }

    // ---------------------------------------------------------
    // OPEN ANY INSTALLED APP BY DISPLAY NAME
    // ---------------------------------------------------------

    public boolean openInstalledAppByName(String requestedName) {
        if (requestedName == null || requestedName.trim().isEmpty()) {
            return false;
        }

        if (!canLaunchActivityNow()) {
            Log.e(TAG, "Background activity launch permission missing");
            return false;
        }

        String targetName = normalizeAppName(requestedName);

        try {
            Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
            launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            List<ResolveInfo> apps =
                    packageManager.queryIntentActivities(
                            launcherIntent,
                            PackageManager.MATCH_ALL
                    );

            ResolveInfo partialMatch = null;

            for (ResolveInfo app : apps) {
                String label = app.loadLabel(packageManager).toString();
                String normalizedLabel = normalizeAppName(label);

                if (normalizedLabel.equals(targetName)) {
                    return openResolveInfo(app);
                }

                if (partialMatch == null
                        && (normalizedLabel.contains(targetName)
                        || targetName.contains(normalizedLabel))) {

                    partialMatch = app;
                }
            }

            if (partialMatch != null) {
                return openResolveInfo(partialMatch);
            }

            return false;

        } catch (Exception exception) {
            Log.e(TAG, "Installed-app search failed", exception);
            return false;
        }
    }

    private boolean openResolveInfo(ResolveInfo info) {
        if (info == null || info.activityInfo == null) {
            return false;
        }

        try {
            ComponentName componentName = new ComponentName(
                    info.activityInfo.packageName,
                    info.activityInfo.name
            );

            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(componentName);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to open matched app", exception);
            return false;
        }
    }

    private String normalizeAppName(String name) {
        return name.toLowerCase(Locale.ROOT)
                .replace("application", "")
                .replace("app", "")
                .replaceAll("[^a-z0-9]", "")
                .trim();
    }

    // ---------------------------------------------------------
    // CONTACT CALLING
    // ---------------------------------------------------------

    public boolean callContact(String contactName) {
        String phoneNumber = findContactPhoneNumber(contactName);

        if (phoneNumber == null || phoneNumber.isEmpty()) {
            Log.e(TAG, "Contact phone number not found: " + contactName);
            return false;
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
        ) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "CALL_PHONE permission missing");
            return false;
        }

        try {
            TelecomManager telecomManager =
                    (TelecomManager) context.getSystemService(
                            Context.TELECOM_SERVICE
                    );

            if (telecomManager == null) {
                Log.e(TAG, "TelecomManager unavailable");
                return false;
            }

            Uri address = Uri.fromParts(
                    "tel",
                    phoneNumber.replaceAll("\\s+", ""),
                    null
            );

            telecomManager.placeCall(
                    address,
                    new android.os.Bundle()
            );

            Log.i(
                    TAG,
                    "Call requested through TelecomManager for contact: "
                            + contactName
            );

            return true;

        } catch (SecurityException securityException) {
            Log.e(TAG, "Unable to place call: permission/role issue", securityException);
            return false;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to call contact", exception);
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public boolean endCurrentCall() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return false;
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ANSWER_PHONE_CALLS
        ) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "ANSWER_PHONE_CALLS permission missing");
            return false;
        }

        try {
            TelecomManager telecomManager =
                    (TelecomManager) context.getSystemService(
                            Context.TELECOM_SERVICE
                    );

            return telecomManager != null && telecomManager.endCall();
        } catch (Exception exception) {
            Log.e(TAG, "Unable to end current call", exception);
            return false;
        }
    }

    private String findContactPhoneNumber(String contactName) {
        if (contactName == null || contactName.trim().isEmpty()) {
            return null;
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
        ) != PackageManager.PERMISSION_GRANTED) {

            Log.e(TAG, "READ_CONTACTS permission missing");
            return null;
        }

        Cursor cursor = null;

        try {
            String[] projection = {
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            };

            String selection =
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                            + " LIKE ?";

            String[] selectionArgs = {
                    "%" + contactName.trim() + "%"
            };

            cursor = context.getContentResolver().query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                            + " ASC"
            );

            if (cursor == null || !cursor.moveToFirst()) {
                return null;
            }

            int numberIndex = cursor.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.NUMBER
            );

            if (numberIndex < 0) {
                return null;
            }

            return cursor.getString(numberIndex);

        } catch (Exception exception) {
            Log.e(TAG, "Contact search failed", exception);
            return null;

        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    // ---------------------------------------------------------
    // DIRECT SMS MESSAGE
    // ---------------------------------------------------------

    public boolean sendSmsToContact(
            String contactName,
            String message
    ) {
        if (message == null || message.trim().isEmpty()) {
            return false;
        }

        String phoneNumber = findContactPhoneNumber(contactName);
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            return false;
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
        ) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "SEND_SMS permission missing");
            return false;
        }

        try {
            SmsManager smsManager;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                smsManager = context.getSystemService(SmsManager.class);
            } else {
                smsManager = SmsManager.getDefault();
            }

            if (smsManager == null) {
                return false;
            }

            String body = message.trim();
            java.util.ArrayList<String> parts =
                    smsManager.divideMessage(body);

            if (parts.size() > 1) {
                smsManager.sendMultipartTextMessage(
                        phoneNumber,
                        null,
                        parts,
                        null,
                        null
                );
            } else {
                smsManager.sendTextMessage(
                        phoneNumber,
                        null,
                        body,
                        null,
                        null
                );
            }

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "SMS send failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // WHATSAPP MESSAGE
    // ---------------------------------------------------------

    public boolean sendWhatsAppMessage(
            String contactName,
            String message
    ) {
        String phoneNumber = findContactPhoneNumber(contactName);

        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return false;
        }

        String cleanNumber = phoneNumber.replaceAll("[^0-9]", "");

        /*
         * Indian local 10-digit number.
         */
        if (cleanNumber.length() == 10) {
            cleanNumber = "91" + cleanNumber;
        }

        if (!canLaunchActivityNow()) {
            Log.e(TAG, "Background activity launch permission missing");
            return false;
        }

        try {
            String encodedMessage = URLEncoder.encode(
                    message == null ? "" : message,
                    StandardCharsets.UTF_8.name()
            );

            Uri uri = Uri.parse(
                    "https://wa.me/"
                            + cleanNumber
                            + "?text="
                            + encodedMessage
            );

            Intent whatsappIntent =
                    new Intent(Intent.ACTION_VIEW, uri);

            whatsappIntent.setPackage(AppPackages.WHATSAPP);
            addNewTaskFlagIfRequired(whatsappIntent);

            try {
                context.startActivity(whatsappIntent);
                return true;

            } catch (Exception normalWhatsAppException) {
                whatsappIntent.setPackage(
                        AppPackages.WHATSAPP_BUSINESS
                );

                context.startActivity(whatsappIntent);
                return true;
            }

        } catch (Exception exception) {
            Log.e(TAG, "WhatsApp message failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // ALARM
    // ---------------------------------------------------------

    public boolean setAlarm(
            int hour24,
            int minute,
            String label
    ) {
        if (hour24 < 0 || hour24 > 23
                || minute < 0 || minute > 59) {

            return false;
        }

        try {
            Intent intent =
                    new Intent(AlarmClock.ACTION_SET_ALARM);

            intent.putExtra(AlarmClock.EXTRA_HOUR, hour24);
            intent.putExtra(AlarmClock.EXTRA_MINUTES, minute);
            intent.putExtra(
                    AlarmClock.EXTRA_MESSAGE,
                    label == null ? "Rickyy AI Alarm" : label
            );

            /*
             * true means system clock may create it immediately.
             * Some phones still display confirmation UI.
             */
            intent.putExtra(AlarmClock.EXTRA_SKIP_UI, false);

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to set alarm", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // CALENDAR MEETING
    // ---------------------------------------------------------

    public boolean createMeeting(
            String title,
            long startTimeMillis,
            long endTimeMillis
    ) {
        try {
            Intent intent = new Intent(Intent.ACTION_INSERT);
            intent.setData(CalendarContract.Events.CONTENT_URI);

            intent.putExtra(
                    CalendarContract.Events.TITLE,
                    title == null || title.trim().isEmpty()
                            ? "Meeting"
                            : title
            );

            intent.putExtra(
                    CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    startTimeMillis
            );

            intent.putExtra(
                    CalendarContract.EXTRA_EVENT_END_TIME,
                    endTimeMillis
            );

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to create meeting", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // MUSIC SEARCH
    // ---------------------------------------------------------

    public boolean playMusic(String searchText) {
        if (searchText == null || searchText.trim().isEmpty()) {
            return false;
        }

        try {
            Intent youtubeSearchIntent =
                    new Intent(Intent.ACTION_SEARCH);

            youtubeSearchIntent.setPackage(AppPackages.YOUTUBE);

            youtubeSearchIntent.putExtra(
                    SearchManager.QUERY,
                    searchText
            );

            addNewTaskFlagIfRequired(youtubeSearchIntent);

            try {
                context.startActivity(youtubeSearchIntent);
                return true;

            } catch (Exception youtubeException) {
                String encodedQuery = URLEncoder.encode(
                        searchText,
                        StandardCharsets.UTF_8.name()
                );

                Intent browserIntent = new Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                                "https://www.youtube.com/results?search_query="
                                        + encodedQuery
                        )
                );

                addNewTaskFlagIfRequired(browserIntent);
                context.startActivity(browserIntent);

                return true;
            }

        } catch (Exception exception) {
            Log.e(TAG, "Music search failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // FLASHLIGHT
    // ---------------------------------------------------------

    public boolean setFlashlight(boolean turnOn) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
        ) != PackageManager.PERMISSION_GRANTED) {

            Log.e(TAG, "CAMERA permission missing");
            return false;
        }

        try {
            CameraManager cameraManager =
                    (CameraManager) context.getSystemService(
                            Context.CAMERA_SERVICE
                    );

            if (cameraManager == null) {
                return false;
            }

            String cameraId =
                    findBackCameraWithFlash(cameraManager);

            if (cameraId == null) {
                return false;
            }

            cameraManager.setTorchMode(cameraId, turnOn);
            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Flashlight operation failed", exception);
            return false;
        }
    }

    private String findBackCameraWithFlash(
            CameraManager cameraManager
    ) {
        try {
            for (String cameraId :
                    cameraManager.getCameraIdList()) {

                CameraCharacteristics characteristics =
                        cameraManager.getCameraCharacteristics(cameraId);

                Boolean hasFlash = characteristics.get(
                        CameraCharacteristics.FLASH_INFO_AVAILABLE
                );

                Integer lensFacing = characteristics.get(
                        CameraCharacteristics.LENS_FACING
                );

                if (Boolean.TRUE.equals(hasFlash)
                        && lensFacing != null
                        && lensFacing
                        == CameraCharacteristics.LENS_FACING_BACK) {

                    return cameraId;
                }
            }

        } catch (Exception exception) {
            Log.e(TAG, "Camera flash search failed", exception);
        }

        return null;
    }

    // ---------------------------------------------------------
    // CAMERA / SELFIE / GALLERY
    // ---------------------------------------------------------

    public boolean openCamera() {
        try {
            Intent intent =
                    new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

            if (intent.resolveActivity(packageManager) == null) {
                return false;
            }

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to open camera", exception);
            return false;
        }
    }

    public boolean takeSelfie() {
        try {
            Intent intent =
                    new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

            /*
             * Different camera apps support different extras.
             * These extras request the front camera where supported.
             */
            intent.putExtra(
                    "android.intent.extras.CAMERA_FACING",
                    1
            );

            intent.putExtra(
                    "android.intent.extra.USE_FRONT_CAMERA",
                    true
            );

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                intent.putExtra(
                        "android.intent.extras.LENS_FACING_FRONT",
                        1
                );
            }

            if (intent.resolveActivity(packageManager) == null) {
                return false;
            }

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to open selfie camera", exception);
            return false;
        }
    }

    public boolean openGallery() {
        try {
            Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            );

            if (intent.resolveActivity(packageManager) == null) {
                return false;
            }

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to open gallery", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // GOOGLE MAPS NAVIGATION
    // ---------------------------------------------------------

    public boolean navigateTo(String destination) {
        if (destination == null || destination.trim().isEmpty()) {
            return false;
        }

        try {
            Uri navigationUri = Uri.parse(
                    "google.navigation:q="
                            + Uri.encode(destination.trim())
            );

            Intent mapsIntent =
                    new Intent(Intent.ACTION_VIEW, navigationUri);

            mapsIntent.setPackage(AppPackages.GOOGLE_MAPS);
            addNewTaskFlagIfRequired(mapsIntent);

            try {
                context.startActivity(mapsIntent);
                return true;

            } catch (Exception mapsException) {
                Uri browserUri = Uri.parse(
                        "geo:0,0?q="
                                + Uri.encode(destination.trim())
                );

                Intent fallbackIntent =
                        new Intent(Intent.ACTION_VIEW, browserUri);

                addNewTaskFlagIfRequired(fallbackIntent);
                context.startActivity(fallbackIntent);

                return true;
            }

        } catch (Exception exception) {
            Log.e(TAG, "Navigation failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // BATTERY
    // ---------------------------------------------------------

    public int getBatteryPercentage() {
        try {
            BatteryManager batteryManager =
                    (BatteryManager) context.getSystemService(
                            Context.BATTERY_SERVICE
                    );

            if (batteryManager == null) {
                return -1;
            }

            return batteryManager.getIntProperty(
                    BatteryManager.BATTERY_PROPERTY_CAPACITY
            );

        } catch (Exception exception) {
            Log.e(TAG, "Battery read failed", exception);
            return -1;
        }
    }

    // ---------------------------------------------------------
    // VOLUME
    // ---------------------------------------------------------

    public boolean setMediaVolumePercentage(int percentage) {
        int safePercentage =
                Math.max(0, Math.min(100, percentage));

        try {
            AudioManager audioManager =
                    (AudioManager) context.getSystemService(
                            Context.AUDIO_SERVICE
                    );

            if (audioManager == null) {
                return false;
            }

            int maximumVolume =
                    audioManager.getStreamMaxVolume(
                            AudioManager.STREAM_MUSIC
                    );

            int requestedVolume = Math.round(
                    maximumVolume * (safePercentage / 100f)
            );

            audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    requestedVolume,
                    AudioManager.FLAG_SHOW_UI
            );

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Volume change failed", exception);
            return false;
        }
    }

    public boolean increaseMediaVolume() {
        try {
            AudioManager audioManager =
                    (AudioManager) context.getSystemService(
                            Context.AUDIO_SERVICE
                    );

            if (audioManager == null) {
                return false;
            }

            audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
            );

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Volume increase failed", exception);
            return false;
        }
    }

    public boolean decreaseMediaVolume() {
        try {
            AudioManager audioManager =
                    (AudioManager) context.getSystemService(
                            Context.AUDIO_SERVICE
                    );

            if (audioManager == null) {
                return false;
            }

            audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
            );

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Volume decrease failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // WI-FI / BLUETOOTH
    // ---------------------------------------------------------

    public boolean openWifiControls() {
        try {
            Intent intent;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                intent = new Intent(Settings.Panel.ACTION_WIFI);
            } else {
                intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
            }

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Wi-Fi panel failed", exception);
            return false;
        }
    }

    public boolean requestBluetoothOn() {
        try {
            Intent intent =
                    new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            return openBluetoothSettings();
        }
    }

    public boolean openBluetoothSettings() {
        try {
            Intent intent =
                    new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Bluetooth settings failed", exception);
            return false;
        }
    }

    // ---------------------------------------------------------
    // SETTINGS / PLAY STORE / HOME
    // ---------------------------------------------------------

    public boolean openSettings() {
        try {
            Intent intent =
                    new Intent(Settings.ACTION_SETTINGS);

            addNewTaskFlagIfRequired(intent);
            context.startActivity(intent);

            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Settings failed", exception);
            return false;
        }
    }

    public boolean openPlayStore() {
        try {
            Intent marketIntent = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://search?q=apps")
            );

            marketIntent.setPackage(AppPackages.PLAY_STORE);
            addNewTaskFlagIfRequired(marketIntent);
            context.startActivity(marketIntent);

            return true;

        } catch (Exception marketException) {
            try {
                Intent browserIntent = new Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                                "https://play.google.com/store/search"
                                        + "?q=apps&c=apps"
                        )
                );

                addNewTaskFlagIfRequired(browserIntent);
                context.startActivity(browserIntent);

                return true;

            } catch (Exception browserException) {
                Log.e(TAG, "Play Store failed", browserException);
                return false;
            }
        }
    }

    public boolean goHome() {
        if (!canLaunchActivityNow()) {
            Log.e(TAG, "Background activity launch permission missing");
            return false;
        }

        try {
            Intent homeIntent =
                    new Intent(Intent.ACTION_MAIN);

            homeIntent.addCategory(Intent.CATEGORY_HOME);
            homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            context.startActivity(homeIntent);
            return true;

        } catch (Exception exception) {
            Log.e(TAG, "Unable to go Home", exception);
            return false;
        }
    }

    private void addNewTaskFlagIfRequired(Intent intent) {
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
    }
}