package com.vidlingo.feature.player

import androidx.lifecycle.ViewModel
import com.vidlingo.core.mastery.CefrLexicon
import com.vidlingo.feature.srs.SrsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 仅用于把已有单例依赖递给 VideoPlayerScreen，避免 Composable 直接访问 Hilt 图。 */
@HiltViewModel
class PlayerDepsViewModel @Inject constructor(
    val cefrLexicon: CefrLexicon,
    val srsRepository: SrsRepository,
) : ViewModel()
