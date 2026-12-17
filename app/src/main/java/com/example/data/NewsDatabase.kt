package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.AnimatedStickerItem
import com.example.model.AnimatedStickerKind
import com.example.model.AspectRatioOption
import com.example.model.AudioConfig
import com.example.model.AutoContentStyle
import com.example.model.AutoSfxKind
import com.example.model.ClipType
import com.example.model.FitMode
import com.example.model.LogoConfig
import com.example.model.LogoPosition
import com.example.model.LowerThirdStyle
import com.example.model.MediaClip
import com.example.model.MotionCardStyle
import com.example.model.NewsFilter
import com.example.model.NewsProject
import com.example.model.NewsTransition
import com.example.model.OverlayStyle
import com.example.model.PhotoMotionPreset
import com.example.model.StickerMotion
import com.example.model.SubtitleAnimation
import com.example.model.SubtitleCue
import com.example.model.SubtitleFontOption
import com.example.model.SubtitleLineMode
import com.example.model.SubtitlePresetStyle
import com.example.model.SubtitleStyleConfig
import com.example.model.TextOverlayItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "news_projects")
data class NewsProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val templateId: String,
    val payloadJson: String,
    val updatedAtMs: Long
)

@Dao
interface NewsProjectDao {
    @Query("SELECT * FROM news_projects ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<NewsProjectEntity>>

    @Query("SELECT * FROM news_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NewsProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NewsProjectEntity)

    @Query("DELETE FROM news_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [NewsProjectEntity::class], version = 1, exportSchema = false)
abstract class NewsCutDatabase : RoomDatabase() {
    abstract fun projectDao(): NewsProjectDao

    companion object {
        @Volatile
        private var INSTANCE: NewsCutDatabase? = null

        fun getInstance(context: Context): NewsCutDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NewsCutDatabase::class.java,
                    "newscut_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class NewsProjectRepository(private val dao: NewsProjectDao) {

    val projects: Flow<List<NewsProject>> = dao.observeAll().map { entities ->
        entities.mapNotNull { runCatching { decodeProject(it.payloadJson) }.getOrNull() }
    }

    suspend fun getProject(id: String): NewsProject? {
        val entity = dao.getById(id) ?: return null
        return runCatching { decodeProject(entity.payloadJson) }.getOrNull()
    }

    suspend fun saveProject(project: NewsProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        dao.upsert(
            NewsProjectEntity(
                id = updated.id,
                title = updated.title,
                templateId = updated.templateId,
                payloadJson = encodeProject(updated),
                updatedAtMs = updated.updatedAtMs
            )
        )
    }

    suspend fun deleteProject(id: String) {
        dao.deleteById(id)
    }

    private fun encodeProject(p: NewsProject): String {
        val root = JSONObject().apply {
            put("id", p.id)
            put("title", p.title)
            put("templateId", p.templateId)
            put("aspectRatio", p.aspectRatio.name)
            put("primaryColorHex", p.primaryColorHex)
            put("accentColorHex", p.accentColorHex)
            put("lowerThirdStyle", p.lowerThirdStyle.name)
            put("showLiveBadge", p.showLiveBadge)
            put("liveBadgeLabel", p.liveBadgeLabel)
            put("headlineText", p.headlineText)
            put("subHeadlineText", p.subHeadlineText)
            put("tickerText", p.tickerText)
            put("sourceCredit", p.sourceCredit)
            put("scriptText", p.scriptText)
            put("showLowerThird", p.showLowerThird)
            put("showTicker", p.showTicker)
            put("showProgressBar", p.showProgressBar)
            put("contentStyle", p.contentStyle.name)
            put("updatedAtMs", p.updatedAtMs)

            put("clips", JSONArray().apply {
                p.clips.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("uri", c.uri)
                        put("type", c.type.name)
                        put("title", c.title)
                        put("durationMs", c.durationMs)
                        put("sourceDurationMs", c.sourceDurationMs)
                        put("trimStartMs", c.trimStartMs)
                        put("trimEndMs", c.trimEndMs)
                        put("fitMode", c.fitMode.name)
                        put("motionPreset", c.motionPreset.name)
                        put("transitionOut", c.transitionOut.name)
                        put("filter", c.filter.name)
                        put("brightness", c.brightness.toDouble())
                        put("contrast", c.contrast.toDouble())
                        put("volume", c.volume.toDouble())
                        put("speed", c.speed.toDouble())
                        put("sceneThemeId", c.sceneThemeId)
                    })
                }
            })

            put("animatedStickers", JSONArray().apply {
                p.animatedStickers.forEach { st ->
                    put(JSONObject().apply {
                        put("id", st.id)
                        put("kind", st.kind.name)
                        put("catalogId", st.catalogId)
                        put("customGifUri", st.customGifUri ?: "")
                        put("label", st.label)
                        put("calloutBadge", st.calloutBadge)
                        put("cardSubtext", st.cardSubtext)
                        put("motionCardStyle", st.motionCardStyle.name)
                        put("isNegated", st.isNegated)
                        put("sfxKind", st.sfxKind.name)
                        put("startMs", st.startMs)
                        put("endMs", st.endMs)
                        put("xNorm", st.xNorm.toDouble())
                        put("yNorm", st.yNorm.toDouble())
                        put("scale", st.scale.toDouble())
                        put("motion", st.motion.name)
                    })
                }
            })

            put("textOverlays", JSONArray().apply {
                p.textOverlays.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("text", t.text)
                        put("startMs", t.startMs)
                        put("endMs", t.endMs)
                        put("xNorm", t.xNorm.toDouble())
                        put("yNorm", t.yNorm.toDouble())
                        put("scale", t.scale.toDouble())
                        put("style", t.style.name)
                        put("textColorArgb", t.textColorArgb)
                    })
                }
            })

            put("audio", JSONObject().apply {
                put("voiceoverUri", p.audio.voiceoverUri ?: "")
                put("voiceoverName", p.audio.voiceoverName)
                put("voiceoverVolume", p.audio.voiceoverVolume.toDouble())
                put("voiceoverDurationMs", p.audio.voiceoverDurationMs)
                put("voiceBoost", p.audio.voiceBoost)
                put("bgmUri", p.audio.bgmUri ?: "")
                put("bgmName", p.audio.bgmName)
                put("bgmPresetId", p.audio.bgmPresetId ?: "")
                put("bgmVolume", p.audio.bgmVolume.toDouble())
                put("autoDucking", p.audio.autoDucking)
                put("sfxOnTransitions", p.audio.sfxOnTransitions)
            })

            put("logo", JSONObject().apply {
                put("enabled", p.logo.enabled)
                put("customUri", p.logo.customUri ?: "")
                put("channelTag", p.logo.channelTag)
                put("position", p.logo.position.name)
                put("sizePercent", p.logo.sizePercent.toDouble())
                put("opacity", p.logo.opacity.toDouble())
                put("animatedPulse", p.logo.animatedPulse)
            })

            put("subtitles", JSONObject().apply {
                val s = p.subtitles
                put("enabled", s.enabled)
                put("fileName", s.fileName)
                put("preset", s.preset.name)
                put("lineMode", s.lineMode.name)
                put("font", s.font.name)
                put("animation", s.animation.name)
                put("textColorArgb", s.textColorArgb)
                put("highlightColorArgb", s.highlightColorArgb)
                put("strokeColorArgb", s.strokeColorArgb)
                put("fontSizeScale", s.fontSizeScale.toDouble())
                put("yNorm", s.yNorm.toDouble())
                put("cues", JSONArray().apply {
                    s.cues.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("index", c.index)
                            put("startMs", c.startMs)
                            put("endMs", c.endMs)
                            put("text", c.text)
                        })
                    }
                })
            })
        }
        return root.toString()
    }

    private fun decodeProject(jsonStr: String): NewsProject {
        val root = JSONObject(jsonStr)
        val clipsArr = root.optJSONArray("clips") ?: JSONArray()
        val clips = buildList {
            for (i in 0 until clipsArr.length()) {
                val o = clipsArr.getJSONObject(i)
                add(
                    MediaClip(
                        id = o.getString("id"),
                        uri = o.getString("uri"),
                        type = enumOrDefault(o.optString("type"), ClipType.PHOTO),
                        title = o.optString("title", "Clip"),
                        durationMs = o.optLong("durationMs", 4000L),
                        sourceDurationMs = o.optLong("sourceDurationMs", 4000L),
                        trimStartMs = o.optLong("trimStartMs", 0L),
                        trimEndMs = o.optLong("trimEndMs", 4000L),
                        fitMode = enumOrDefault(o.optString("fitMode"), FitMode.AUTO_FIT),
                        motionPreset = enumOrDefault(o.optString("motionPreset"), PhotoMotionPreset.ZOOM_IN),
                        transitionOut = enumOrDefault(o.optString("transitionOut"), NewsTransition.FLASH_WHITE),
                        filter = enumOrDefault(o.optString("filter"), NewsFilter.BROADCAST_CRISP),
                        brightness = o.optDouble("brightness", 0.0).toFloat(),
                        contrast = o.optDouble("contrast", 1.0).toFloat(),
                        volume = o.optDouble("volume", 0.4).toFloat(),
                        speed = o.optDouble("speed", 1.0).toFloat(),
                        sceneThemeId = o.optString("sceneThemeId", "")
                    )
                )
            }
        }

        val stickersArr = root.optJSONArray("animatedStickers") ?: JSONArray()
        val animatedStickers = buildList {
            for (i in 0 until stickersArr.length()) {
                val o = stickersArr.getJSONObject(i)
                val kind = enumOrDefault(o.optString("kind"), AnimatedStickerKind.BREAKING_SIREN)
                add(
                    AnimatedStickerItem(
                        id = o.optString("id", java.util.UUID.randomUUID().toString()),
                        kind = kind,
                        catalogId = o.optString("catalogId", ""),
                        customGifUri = o.optString("customGifUri").ifBlank { null },
                        label = o.optString("label", kind.title),
                        calloutBadge = o.optString("calloutBadge", ""),
                        cardSubtext = o.optString("cardSubtext", ""),
                        motionCardStyle = enumOrDefault(o.optString("motionCardStyle"), MotionCardStyle.NONE),
                        isNegated = o.optBoolean("isNegated", false),
                        sfxKind = enumOrDefault(o.optString("sfxKind"), AutoSfxKind.AUTO),
                        startMs = o.optLong("startMs", 0L),
                        endMs = o.optLong("endMs", 4000L),
                        xNorm = o.optDouble("xNorm", 0.5).toFloat(),
                        yNorm = o.optDouble("yNorm", 0.42).toFloat(),
                        scale = o.optDouble("scale", 1.0).toFloat(),
                        motion = enumOrDefault(o.optString("motion"), kind.defaultMotion)
                    )
                )
            }
        }

        val overlaysArr = root.optJSONArray("textOverlays") ?: JSONArray()
        val overlays = buildList {
            for (i in 0 until overlaysArr.length()) {
                val o = overlaysArr.getJSONObject(i)
                add(
                    TextOverlayItem(
                        id = o.getString("id"),
                        text = o.getString("text"),
                        startMs = o.optLong("startMs", 0L),
                        endMs = o.optLong("endMs", 5000L),
                        xNorm = o.optDouble("xNorm", 0.5).toFloat(),
                        yNorm = o.optDouble("yNorm", 0.28).toFloat(),
                        scale = o.optDouble("scale", 1.0).toFloat(),
                        style = enumOrDefault(o.optString("style"), OverlayStyle.RED_PILL),
                        textColorArgb = o.optLong("textColorArgb", 0xFFFFFFFFL)
                    )
                )
            }
        }

        val audioObj = root.optJSONObject("audio") ?: JSONObject()
        val audio = AudioConfig(
            voiceoverUri = audioObj.optString("voiceoverUri").ifBlank { null },
            voiceoverName = audioObj.optString("voiceoverName", ""),
            voiceoverVolume = audioObj.optDouble("voiceoverVolume", 1.0).toFloat(),
            voiceoverDurationMs = audioObj.optLong("voiceoverDurationMs", 0L),
            voiceBoost = audioObj.optBoolean("voiceBoost", true),
            bgmUri = audioObj.optString("bgmUri").ifBlank { null },
            bgmName = audioObj.optString("bgmName", ""),
            bgmPresetId = audioObj.optString("bgmPresetId").ifBlank { null },
            bgmVolume = audioObj.optDouble("bgmVolume", 0.28).toFloat(),
            autoDucking = audioObj.optBoolean("autoDucking", true),
            sfxOnTransitions = audioObj.optBoolean("sfxOnTransitions", true)
        )

        val logoObj = root.optJSONObject("logo") ?: JSONObject()
        val logo = LogoConfig(
            enabled = logoObj.optBoolean("enabled", true),
            customUri = logoObj.optString("customUri").ifBlank { null },
            channelTag = logoObj.optString("channelTag", ""),
            position = enumOrDefault(logoObj.optString("position"), LogoPosition.TOP_RIGHT),
            sizePercent = logoObj.optDouble("sizePercent", 0.13).toFloat(),
            opacity = logoObj.optDouble("opacity", 0.92).toFloat(),
            animatedPulse = logoObj.optBoolean("animatedPulse", true)
        )

        val subObj = root.optJSONObject("subtitles")
        val subtitles = if (subObj != null) {
            val cuesArr = subObj.optJSONArray("cues") ?: JSONArray()
            val cues = buildList {
                for (i in 0 until cuesArr.length()) {
                    val c = cuesArr.getJSONObject(i)
                    add(
                        SubtitleCue(
                            id = c.optString("id", java.util.UUID.randomUUID().toString()),
                            index = c.optInt("index", i + 1),
                            startMs = c.optLong("startMs", 0L),
                            endMs = c.optLong("endMs", 2000L),
                            text = c.optString("text", "")
                        )
                    )
                }
            }
            SubtitleStyleConfig(
                enabled = subObj.optBoolean("enabled", true),
                fileName = subObj.optString("fileName", ""),
                preset = enumOrDefault(subObj.optString("preset"), SubtitlePresetStyle.HIGHLIGHTER_PEN),
                lineMode = enumOrDefault(subObj.optString("lineMode"), SubtitleLineMode.MULTILINE),
                font = enumOrDefault(subObj.optString("font"), SubtitleFontOption.HIND_SILIGURI),
                animation = enumOrDefault(subObj.optString("animation"), SubtitleAnimation.POP_IN),
                textColorArgb = subObj.optLong("textColorArgb", 0xFFFFFFFFL),
                highlightColorArgb = subObj.optLong("highlightColorArgb", 0xFFB81D9EL),
                strokeColorArgb = subObj.optLong("strokeColorArgb", 0xFF0A0D14L),
                fontSizeScale = subObj.optDouble("fontSizeScale", 1.0).toFloat(),
                yNorm = subObj.optDouble("yNorm", 0.67).toFloat(),
                cues = cues
            )
        } else {
            SubtitleStyleConfig()
        }

        return NewsProject(
            id = root.getString("id"),
            title = root.optString("title", "News Project"),
            templateId = root.optString("templateId", "breaking_24"),
            aspectRatio = enumOrDefault(root.optString("aspectRatio"), AspectRatioOption.RATIO_16_9),
            primaryColorHex = root.optLong("primaryColorHex", 0xFFE11D48L),
            accentColorHex = root.optLong("accentColorHex", 0xFFF59E0BL),
            lowerThirdStyle = enumOrDefault(root.optString("lowerThirdStyle"), LowerThirdStyle.BREAKING_BAR),
            showLiveBadge = root.optBoolean("showLiveBadge", true),
            liveBadgeLabel = root.optString("liveBadgeLabel", "BREAKING"),
            headlineText = root.optString("headlineText", "BREAKING NEWS"),
            subHeadlineText = root.optString("subHeadlineText", ""),
            tickerText = root.optString("tickerText", ""),
            sourceCredit = root.optString("sourceCredit", ""),
            scriptText = root.optString("scriptText", ""),
            showLowerThird = root.optBoolean("showLowerThird", true),
            showTicker = root.optBoolean("showTicker", true),
            showProgressBar = root.optBoolean("showProgressBar", false),
            contentStyle = enumOrDefault(root.optString("contentStyle"), AutoContentStyle.AUTO_DETECT),
            clips = clips,
            textOverlays = overlays,
            animatedStickers = animatedStickers,
            subtitles = subtitles,
            audio = audio,
            logo = logo,
            updatedAtMs = root.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T {
        if (value.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
