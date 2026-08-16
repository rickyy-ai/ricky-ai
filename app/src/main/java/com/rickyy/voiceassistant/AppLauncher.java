package com.rickyy.voiceassistant;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.widget.Toast;

public class AppLauncher {

    private final Context context;

    public AppLauncher(Context context) {
        this.context = context;
    }

    public boolean launchApp(String packageName) {

        try {

            PackageManager pm = context.getPackageManager();

            Intent intent = pm.getLaunchIntentForPackage(packageName);

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return true;
            }

            Toast.makeText(
                    context,
                    "App is not installed",
                    Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {

            Toast.makeText(
                    context,
                    "Unable to open app",
                    Toast.LENGTH_SHORT
            ).show();
        }

        return false;
    }
}