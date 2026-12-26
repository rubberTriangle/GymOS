package com.rubbertriangle.gymos.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.rubbertriangle.gymos.domain.Rec
import com.rubbertriangle.gymos.domain.decodeData
import com.rubbertriangle.gymos.domain.encodeData

/** Una tabla de registros {id, kind, u, del, data JSON}: igual que la versión web. */
class Db(context: Context) : SQLiteOpenHelper(context, "gymos.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records(id TEXT PRIMARY KEY, kind TEXT NOT NULL, u INTEGER NOT NULL, del INTEGER NOT NULL, data TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun all(): List<Rec> = readableDatabase.rawQuery("SELECT id,kind,u,del,data FROM records", null).use { c ->
        val out = ArrayList<Rec>()
        while (c.moveToNext()) {
            // Un registro ilegible se omite, pero no se borra de la base de datos.
            runCatching { out.add(Rec(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3) == 1, decodeData(c.getString(1), c.getString(4)))) }
        }
        out
    }

    fun save(records: List<Rec>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (r in records) {
                val v = ContentValues().apply {
                    put("id", r.id); put("kind", r.kind); put("u", r.u); put("del", if (r.del) 1 else 0); put("data", encodeData(r))
                }
                db.insertWithOnConflict("records", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
