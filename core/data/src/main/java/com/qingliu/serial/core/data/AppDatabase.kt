package com.qingliu.serial.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AppDatabase(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE devices (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                mac TEXT NOT NULL,
                link_type TEXT NOT NULL,
                remark TEXT,
                location TEXT,
                monitor_point TEXT,
                owner TEXT,
                hardware TEXT,
                spp_uuid TEXT,
                ble_service TEXT,
                ble_rx TEXT,
                ble_tx TEXT,
                write_with_response INTEGER DEFAULT 1,
                ble_mtu INTEGER DEFAULT 247,
                connect_timeout INTEGER DEFAULT 8,
                auto_reconnect INTEGER DEFAULT 1,
                default_input_mode TEXT,
                default_encoding TEXT,
                default_ending TEXT,
                default_protocol TEXT,
                default_frame_end TEXT,
                default_checksum TEXT,
                preview_before_send INTEGER DEFAULT 1,
                last_connected_at INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_device_mac ON devices(mac, link_type)")
        db.execSQL(
            """
            CREATE TABLE commands (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                grp TEXT,
                note TEXT,
                mode TEXT,
                hex TEXT,
                text TEXT,
                encoding TEXT,
                ending TEXT,
                checksum TEXT,
                ord TEXT,
                head_hex TEXT,
                tail_hex TEXT,
                risk TEXT,
                risk_note TEXT,
                is_estop INTEGER DEFAULT 0,
                created_at INTEGER,
                updated_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE sessions (
                id TEXT PRIMARY KEY,
                device_id INTEGER DEFAULT 0,
                device_name TEXT,
                mac TEXT,
                link_type TEXT,
                site TEXT,
                operator TEXT,
                sample_id TEXT,
                note TEXT,
                started_at INTEGER,
                ended_at INTEGER DEFAULT 0,
                tx_count INTEGER DEFAULT 0,
                rx_count INTEGER DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE frames (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id TEXT NOT NULL,
                ts INTEGER,
                direction TEXT,
                bytes_hex TEXT,
                fmt TEXT,
                note TEXT,
                risk INTEGER DEFAULT 0,
                error INTEGER DEFAULT 0,
                text_preview TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_frame_session ON frames(session_id, ts)")
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                text TEXT,
                mode TEXT,
                ts INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE devices ADD COLUMN ble_mtu INTEGER DEFAULT 247")
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        const val DB_NAME = "qingliu.db"
        const val DB_VERSION = 2
    }
}
