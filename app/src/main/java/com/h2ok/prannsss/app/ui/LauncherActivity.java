package com.h2ok.prannsss.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.h2ok.prannsss.app.ui.gallery.ComponentGalleryActivity;

import dagger.hilt.android.AndroidEntryPoint;

/** Entry activity. Stage 0: shows the component gallery. Stage 1 routes to sign-in or a role shell. */
@AndroidEntryPoint
public class LauncherActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        startActivity(new Intent(this, ComponentGalleryActivity.class));
        finish();
    }
}
