package com.vidlingo.core.ui

import androidx.annotation.StringRes
import com.vidlingo.app.R

enum class BottomNavDestination(@StringRes val labelRes: Int, val route: String) {
    MEDIA(R.string.tab_media, "media"),
    REVIEW(R.string.tab_review, "review"),
    VOCABULARY(R.string.tab_vocabulary, "vocabulary"),
    SETTINGS(R.string.tab_settings, "settings"),
}
