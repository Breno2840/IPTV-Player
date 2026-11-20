package com.breno.iptv.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ChannelStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "iptv.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE playlists(id TEXT PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, source TEXT NOT NULL)")
        db.execSQL("CREATE TABLE channels(id TEXT NOT NULL, playlist_id TEXT NOT NULL, name TEXT NOT NULL, url TEXT NOT NULL, number INTEGER, logo TEXT, group_name TEXT, epg_id TEXT, PRIMARY KEY(id, playlist_id))")
        db.execSQL("CREATE INDEX channels_playlist ON channels(playlist_id)")
        db.execSQL("CREATE TABLE favorites(channel_id TEXT PRIMARY KEY)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("CREATE TABLE IF NOT EXISTS favorites(channel_id TEXT PRIMARY KEY)")
    }
    fun favorites(): Set<String> = readableDatabase.rawQuery("SELECT channel_id FROM favorites", null).use { cursor ->
        buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }
    fun setFavorite(channelId: String, favorite: Boolean) {
        if (favorite) writableDatabase.insertWithOnConflict("favorites", null, ContentValues().apply { put("channel_id", channelId) }, SQLiteDatabase.CONFLICT_IGNORE)
        else writableDatabase.delete("favorites", "channel_id=?", arrayOf(channelId))
    }
    fun deletePlaylist(playlistId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try { db.delete("channels", "playlist_id=?", arrayOf(playlistId)); db.delete("playlists", "id=?", arrayOf(playlistId)); db.setTransactionSuccessful() }
        finally { db.endTransaction() }
    }
    fun put(playlist: Playlist, channels: List<Channel>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict("playlists", null, ContentValues().apply {
                put("id", playlist.id); put("name", playlist.name); put("kind", playlist.kind); put("source", playlist.source)
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.delete("channels", "playlist_id=?", arrayOf(playlist.id))
            for (c in channels) db.insertWithOnConflict("channels", null, ContentValues().apply {
                put("id", c.id); put("playlist_id", playlist.id); put("name", c.name); put("url", c.url)
                if (c.number != null) put("number", c.number) else putNull("number")
                put("logo", c.logo); put("group_name", c.group); put("epg_id", c.epgId)
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun playlists(): List<Playlist> = readableDatabase.rawQuery("SELECT id,name,kind,source FROM playlists ORDER BY name", null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(Playlist(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3))) }
    }
    fun channels(playlistId: String): List<Channel> = readableDatabase.rawQuery("SELECT id,name,url,number,logo,group_name,epg_id FROM channels WHERE playlist_id=? ORDER BY COALESCE(number,2147483647),name", arrayOf(playlistId)).use { cursor ->
        buildList { while (cursor.moveToNext()) add(Channel(cursor.getString(0), cursor.getString(1), cursor.getString(2), if (cursor.isNull(3)) null else cursor.getInt(3), cursor.getString(4), cursor.getString(5), cursor.getString(6), playlistId)) }
    }
}
