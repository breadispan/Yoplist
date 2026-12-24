package com.yoplist.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yoplist.app.data.local.db.dao.PaymentPromotionDao
import com.yoplist.app.data.local.db.dao.ShoppingItemDao
import com.yoplist.app.data.local.db.dao.ShoppingListDao
import com.yoplist.app.data.local.db.dao.TagDao
import com.yoplist.app.data.local.db.entity.PaymentPromotionEntity
import com.yoplist.app.data.local.db.entity.ShoppingItemEntity
import com.yoplist.app.data.local.db.entity.ShoppingListEntity
import com.yoplist.app.data.local.db.entity.TagEntity

@Database(
    entities = [
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        TagEntity::class,
        PaymentPromotionEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class YoplistDatabase : RoomDatabase() {
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun tagDao(): TagDao
    abstract fun paymentPromotionDao(): PaymentPromotionDao

    companion object {
        /**
         * v1 -> v2: promociones individuales por producto y migración de la
         * paleta de etiquetas a tonos desaturados.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE shopping_items ADD COLUMN individualPromotionId TEXT DEFAULT NULL"
                )
                // Paleta desaturada por defecto para etiquetas existentes.
                db.execSQL("UPDATE tags SET colorHex = 0xFFD8A7A7 WHERE colorHex NOT IN (0xFFD8A7A7, 0xFFC68F82, 0xFFA8BBCB, 0xFF899EAD, 0xFFE8D9A8, 0xFFE9DFAF, 0xFFC5B4D8, 0xFFB69AAA, 0xFFA3B18A, 0xFFAFC8B5)")
                db.execSQL("UPDATE tags SET colorHex = 0xFFC68F82 WHERE colorHex = 0xFF1565C0")
                db.execSQL("UPDATE tags SET colorHex = 0xFFA8BBCB WHERE colorHex = 0xFF6A1B9A")
                db.execSQL("UPDATE tags SET colorHex = 0xFFE8D9A8 WHERE colorHex = 0xFFC62828")
                db.execSQL("UPDATE tags SET colorHex = 0xFFA3B18A WHERE colorHex = 0xFF2E7D32")
            }
        }

        /**
         * v2 -> v3: unitPriceCents pasa a ser nullable para permitir productos
         * creados solo con nombre (sin precio).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // SQLite no permite relajar NOT NULL con ALTER: reconstrucción de tabla.
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shopping_items_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        listId TEXT NOT NULL,
                        unitPriceCents INTEGER,
                        quantityDecimal TEXT NOT NULL,
                        description TEXT,
                        tagId TEXT,
                        tagNameSnapshot TEXT,
                        discountType TEXT,
                        discountValue TEXT,
                        discountPerUnit INTEGER NOT NULL,
                        isDiscountActive INTEGER NOT NULL,
                        individualPromotionId TEXT,
                        inputSource TEXT NOT NULL,
                        needsReview INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY (listId) REFERENCES shopping_lists(id) ON DELETE CASCADE ON UPDATE NO ACTION,
                        FOREIGN KEY (tagId) REFERENCES tags(id) ON DELETE SET NULL ON UPDATE NO ACTION
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO shopping_items_new (id, listId, unitPriceCents, quantityDecimal, description, tagId, tagNameSnapshot, discountType, discountValue, discountPerUnit, isDiscountActive, individualPromotionId, inputSource, needsReview, createdAt, sortOrder)
                    SELECT id, listId, unitPriceCents, quantityDecimal, description, tagId, tagNameSnapshot, discountType, discountValue, discountPerUnit, isDiscountActive, individualPromotionId, inputSource, needsReview, createdAt, sortOrder
                    FROM shopping_items
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE shopping_items")
                db.execSQL("ALTER TABLE shopping_items_new RENAME TO shopping_items")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_items_listId_sortOrder ON shopping_items(listId, sortOrder)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_shopping_items_tagId ON shopping_items(tagId)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}
