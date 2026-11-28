package com.fusionlab.fusionmusic

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.fusionlab.fusionmusic.core.image.CoverImages

class FusionApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.updateRepository.maybeAutoCheck()
    }

    override fun newImageLoader(): ImageLoader = CoverImages.newImageLoader(this)
}
