package app.leftover.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.leftover.data.db.LeftoverDatabase
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Installing the new version over an older one as it was: every row survives, and what's new starts empty. */
@RunWith(RobolectricTestRunner::class)
class DatabaseUpgradeTest {
    @Test fun `version 10 data survives`() = survives(10)

    @Test fun `version 12, as in 0_11_0, survives and entries can then keep a history`() = survives(12)

    @Test fun `version 13, as in 0_11_1, survives and sync starts empty`() = survives(13)

    @Test fun `version 14, as in 0_12_0, survives and its bills stay monthly`() = survives(14)

    private fun survives(from: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "upgrade-test.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        val schema = JSONObject(File("schemas/app.leftover.data.db.LeftoverDatabase/$from.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i); val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO accounts (id,name,type,openingBalance,includeInLeft,archived,createdAt) VALUES (1,'Main account','BANK',180000,1,0,1)")
            db.execSQL("INSERT INTO transactions (id,type,amount,accountId,merchant,note,occurredAt,splitOthers,excludeFromBudgets,source,createdAt) VALUES (1,'EXPENSE',180000,1,'','',5,0,0,'MANUAL',5)")
            db.execSQL("INSERT INTO settlements (id,personId,amount,direction,method,occurredAt,note) VALUES (1,1,60000,'THEY_PAID','UPI',7,'thanks')")
            db.execSQL("INSERT INTO card_perks (accountId,points,creditLimit) VALUES (2,0,5000000)")
            db.execSQL("INSERT INTO bills (id,name,amount,dueDay,icon,remindDaysBefore,isSubscription,shared,archived) VALUES (1,'Rent',900000,5,'home',1,0,0,0)")
            db.version = from
        }
        val db = Room.databaseBuilder(context, LeftoverDatabase::class.java, name).allowMainThreadQueries().build()
        try {
            runBlocking {
                assertEquals("Main account" to 180_000L, db.accounts().observeAll().first().single().let { it.name to it.openingBalance })
                assertEquals(180_000L, db.transactions().observeAll().first().single().amount)
                assertEquals(Triple("Rent", 1, null), db.bills().observeAll().first().single().let { Triple(it.name, it.everyMonths, it.firstDueEpochDay) })
                val settlement = db.shared().observeSettlements().first().single()
                assertEquals("thanks", settlement.note); assertEquals(emptySet<Long>(), settlement.coveredIds)
                val perk = db.more().observePerks().first().single()
                assertEquals(emptyList<Any>(), db.more().allChanges())
                db.more().insertChanges(listOf(app.leftover.data.db.EntryChangeEntity(transactionId = 1, at = 9, what = "Amount", was = "₹1,800", now = "₹1,900")))
                assertEquals("₹1,900", db.more().changesOf(1).single().now)
                assertEquals(emptyList<Any>(), db.sync().rows()); assertEquals(emptyList<Any>(), db.sync().facts())
                assertEquals(5_000_000L, perk.creditLimit); assertNull(perk.cashbackBps)
            }
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
