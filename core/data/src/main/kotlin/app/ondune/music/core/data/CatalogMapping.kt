package app.ondune.music.core.data

import app.ondune.music.core.model.*
import app.ondune.music.core.network.*
import kotlinx.serialization.json.*

internal fun JsonObject.rows(vararg names: String): List<JsonObject> =
    (array(*names) ?: invalidResponse()).objects()

internal fun JsonObject.song(): Song? {
    val row = obj("songInfo", "songinfo", "track_info", "Track", "song") ?: this
    val mid = row.text("mid", "songmid", "songMid") ?: return null
    val id = row.long("id", "songid", "songId") ?: return null
    val title = row.text("title", "name", "songname", "songName") ?: return null
    val album = row.obj("album")?.album() ?: row.text("albummid", "albumMid")?.let {
        Album(it, row.text("albumname", "albumName").orEmpty(), coverUrl = cover(it, "M000"))
    }
    val file = row.obj("file")
    val pay = row.obj("pay")
    val qualities = buildSet {
        if ((file?.long("size_128mp3") ?: 1) > 0) add(AudioQuality.STANDARD_128)
        if ((file?.long("size_320mp3", "size_320ogg") ?: 0) > 0) add(AudioQuality.HQ_320)
        if ((file?.long("size_flac") ?: 0) > 0) add(AudioQuality.SQ_FLAC)
        if ((file?.long("size_hires") ?: 0) > 0) add(AudioQuality.HIRES)
        if ((file?.long("size_master", "size_ai") ?: 0) > 0) add(AudioQuality.MASTER)
    }
    val vip = when {
        (pay?.long("price_track") ?: 0) > 0 -> VipType.PURCHASE
        (pay?.long("pay_play", "pay_month") ?: 0) > 0 -> VipType.VIP
        pay != null -> VipType.NONE
        else -> VipType.UNKNOWN
    }
    return Song(mid, id, title, row.text("subtitle").orEmpty(),
        row.array("singer", "singers").objects().mapNotNull { it.artist() }, album,
        row.text("cover", "coverUrl").https() ?: album?.coverUrl,
        (row.long("interval") ?: 0) * 1000L, qualities, vipType = vip,
        mediaMid = file?.text("media_mid") ?: row.text("media_mid") ?: mid,
        sourceType = row.long("type", "songType")?.toInt() ?: 0)
}

internal fun JsonObject.artist(): Artist? {
    val mid = text("mid", "singer_mid", "singerMid", "singerMID") ?: return null
    val name = text("name", "singer_name", "singerName", "title") ?: return null
    return Artist(mid, name, text("singer_pic", "singerPic", "pic", "picUrl").https() ?: cover(mid, "M001"))
}

internal fun JsonObject.album(): Album? {
    val row = obj("albumInfo", "album") ?: this
    val mid = row.text("mid", "albumMid", "albumMID", "albummid") ?: return null
    val title = row.text("name", "title", "albumName", "album_name", "albumname") ?: return null
    return Album(mid, title, row.array("singer", "singers", "singer_list", "v_singer").objects().mapNotNull { it.artist() },
        row.text("pic", "picUrl", "albumPic").https() ?: cover(mid, "M000"))
}

internal fun JsonObject.playlist(owned: Boolean = false, collected: Boolean = false): Playlist? {
    val row = obj("Playlist", "playlist") ?: this
    val basic = row.obj("basic", "base") ?: row
    val directory = basic.long("dirid", "dirId", "directoryId")
    val id = basic.text("tid", "dissid", "dissId", "id", "playlistId", "docid")?.takeUnless { it == "0" }
        ?: directory?.toString() ?: return null
    val title = basic.text("title", "name", "dissname", "dirName", "dirname") ?: return null
    return Playlist(id, title,
        (basic.text("picurl", "imgurl", "logo", "coverUrl", "pic") ?: basic.obj("cover")?.text("default_url", "url")).https(),
        basic.text("desc", "description", "introduction").orEmpty(),
        (basic.long("song_cnt", "songnum", "songCount", "cur_song_num") ?: 0).toInt(), owned, collected, directory)
}

internal fun JsonObject.chart(): Chart? {
    return Chart(text("topId", "id") ?: return null, text("title", "titleShare") ?: return null,
        text("headPicUrl", "frontPicUrl", "picUrl").https())
}

internal fun JsonObject.comment(): Comment? {
    val id = text("CmId", "CommentId", "commentid", "rootcommentid", "id") ?: return null
    val content = text("Content", "content", "rootcommentcontent")
        ?.replace("\\n", "\n")
        ?.trim()
        ?.takeIf { it.isNotEmpty() } ?: return null
    val nick = text("Nick", "nick", "rootcommentnick")?.trim().orEmpty().ifEmpty { "QQ 音乐用户" }
    val avatar = text("Avatar", "avatarurl", "avatar").https()
    val uin = text("EncryptUin", "encrypt_uin", "Uin", "uin").orEmpty()
    val pubSec = long("PubTime", "time") ?: 0L
    val likes = (long("PraiseNum", "praisenum") ?: 0L).toInt()
    return Comment(id, UserProfile(uin, nick, avatar), content, pubSec * 1000L, likes)
}

internal fun String?.https(): String? = when {
    this == null -> null
    startsWith("https://") -> this
    startsWith("http://") -> "https://" + removePrefix("http://")
    startsWith("//") -> "https:$this"
    else -> null
}

private fun cover(mid: String, prefix: String): String? =
    mid.takeIf { it.matches(Regex("[A-Za-z0-9]+")) }?.let {
        val kind = if (prefix == "M001") "T001" else "T002"
        "https://y.gtimg.cn/music/photo_new/${kind}R800x800M000$it.jpg"
    }

internal fun offset(page: Int, pageSize: Int): Int {
    require(page in 1..100_000 && pageSize in 1..100)
    return (page - 1) * pageSize
}

internal fun <T> List<T>.page(page: Int, size: Int, total: Long? = null, more: Boolean? = null): Page<T> =
    Page(this, (page + 1).takeIf { more ?: (total?.let { offset(page, size).toLong() + size < it } ?: (this.size >= size)) })

internal fun <T> List<T>.slice(page: Int, size: Int): Page<T> =
    drop(offset(page, size)).take(size).page(page, size, this.size.toLong())

internal fun JsonObject.flag(name: String): Boolean? =
    (get(name) as? JsonPrimitive)?.let { it.booleanOrNull ?: it.intOrNull?.let { code -> code > 0 } }
