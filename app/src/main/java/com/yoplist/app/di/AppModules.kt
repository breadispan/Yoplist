package com.yoplist.app.di

import android.content.Context
import androidx.room.Room
import com.yoplist.app.data.local.db.YoplistDatabase
import com.yoplist.app.data.local.db.dao.PaymentPromotionDao
import com.yoplist.app.data.local.db.dao.ShoppingItemDao
import com.yoplist.app.data.local.db.dao.ShoppingListDao
import com.yoplist.app.data.local.db.dao.TagDao
import com.yoplist.app.data.repository.RoomShoppingRepository
import com.yoplist.app.data.repository.ShoppingRepository
import com.yoplist.domain.calculator.PurchaseCalculator
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): YoplistDatabase =
        Room.databaseBuilder(
            context,
            YoplistDatabase::class.java,
            "yoplist.db"
        )
            .addMigrations(*YoplistDatabase.ALL_MIGRATIONS)
            .build()

    @Provides
    fun provideShoppingListDao(db: YoplistDatabase): ShoppingListDao = db.shoppingListDao()

    @Provides
    fun provideShoppingItemDao(db: YoplistDatabase): ShoppingItemDao = db.shoppingItemDao()

    @Provides
    fun provideTagDao(db: YoplistDatabase): TagDao = db.tagDao()

    @Provides
    fun providePaymentPromotionDao(db: YoplistDatabase): PaymentPromotionDao =
        db.paymentPromotionDao()
}

@Module
@InstallIn(SingletonComponent::class)
object DomainModule {

    @Provides
    @Singleton
    fun providePurchaseCalculator(): PurchaseCalculator = PurchaseCalculator()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindShoppingRepository(impl: RoomShoppingRepository): ShoppingRepository
}
