package app.reelvocab.di

import app.reelvocab.BuildConfig
import app.reelvocab.core.data.feed.FeedUrlProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppFeedModule {

    @Provides
    @Singleton
    fun provideFeedUrl(): FeedUrlProvider = object : FeedUrlProvider {
        override val url: String = BuildConfig.FEED_URL
    }
}
