package com.rickyy.voiceassistant;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.Settings;

public class PhoneController {

    private final Context context;
    private final AppLauncher appLauncher;

    public PhoneController(Context context) {
        this.context = context;
        this.appLauncher = new AppLauncher(context);
    }

    public boolean openWhatsApp() {
        return appLauncher.launchApp(AppPackages.WHATSAPP);
    }

    public boolean openYouTube() {
        return appLauncher.launchApp(AppPackages.YOUTUBE);
    }

    public boolean openChrome() {
        return appLauncher.launchApp(AppPackages.CHROME);
    }

    public boolean openInstagram() {
        return appLauncher.launchApp(AppPackages.INSTAGRAM);
    }

    public boolean openGmail() {
        return appLauncher.launchApp(AppPackages.GMAIL);
    }

    public boolean openPlayStore() {
        return appLauncher.launchApp(AppPackages.PLAY_STORE);
    }

    public boolean openGoogleMaps() {
        return appLauncher.launchApp(AppPackages.GOOGLE_MAPS);
    }

    public boolean openSpotify() {
        return appLauncher.launchApp(AppPackages.SPOTIFY);
    }

    public boolean openTelegram() {
        return appLauncher.launchApp(AppPackages.TELEGRAM);
    }

    public boolean openFacebook() {
        return appLauncher.launchApp(AppPackages.FACEBOOK);
    }

    public boolean openCamera() {
        try {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            if (intent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(intent);
                return true;
            }
        } catch (Exception ignored) {
        }

        return false;
    }

    public boolean openGallery() {
        try {
            Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            );

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            if (intent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(intent);
                return true;
            }
        } catch (Exception ignored) {
        }

        return false;
    }

    public boolean openSettings() {
        return openSystemScreen(Settings.ACTION_SETTINGS);
    }

    public boolean openWifiSettings() {
        return openSystemScreen(Settings.ACTION_WIFI_SETTINGS);
    }

    public boolean openBluetoothSettings() {
        return openSystemScreen(Settings.ACTION_BLUETOOTH_SETTINGS);
    }

    public boolean openLocationSettings() {
        return openSystemScreen(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
    }

    public boolean openHotspotSettings() {
        return openSystemScreen(Settings.ACTION_WIRELESS_SETTINGS);
    }

    public boolean openCalculator() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_APP_CALCULATOR);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            if (intent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(intent);
                return true;
            }
        } catch (Exception ignored) {
        }

        return false;
    }

    public boolean openWebsite(String url) {
        try {
            Intent intent = new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(url)
            );

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;

        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean openSystemScreen(String action) {
        try {
            Intent intent = new Intent(action);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;

        } catch (Exception ignored) {
            return false;
        }
    }
}