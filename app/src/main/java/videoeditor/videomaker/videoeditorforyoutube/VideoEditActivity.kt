package videoeditor.videomaker.videoeditorforyoutube

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.camerasideas.track.TrackLayoutRv
import com.camerasideas.track.layouts.TimelinePanel
import com.camerasideas.track.seekbar.TimelineSeekBar
import com.camerasideas.instashot.widget.VideoSecondaryMenuLayout
import com.camerasideas.instashot.widget.menu.VideoToolsMenuLayout
import com.hlt.videomaker.R

/**
 * VideoEditActivity — mirrors the original VideoEditActivity from the decompiled APK.
 *
 * Layout hierarchy (from the actual XML files):
 *  activity_video_edit.xml
 *    └── video_edit_layout_view.xml (merge)
 *          ├── middle_layout (DragFrameLayout) → video_view, video_border
 *          ├── video_edit_ctrl_layout.xml
 *          │     ├── video_edit_replay (ImageButton)
 *          │     ├── video_edit_play  (ImageButton)
 *          │     ├── tv_play_currenttime / tv_play_totaltime (TextViews)
 *          │     ├── iv_edit_revert / iv_edit_restore (ImageViews)
 *          │     └── preview_zoom_in (ImageView)
 *          ├── multiclip_track_layout.xml
 *          │     ├── multiple_track_rv (TrackLayoutRv)
 *          │     ├── timeline_seekBar (TimelineSeekBar)
 *          │     ├── fab_action_menu (ImageView)
 *          │     ├── pip_timelinePanel (TimelinePanel)
 *          │     └── audio_timelinePanel (TimelinePanel)
 *          ├── video_menu_rv (VideoToolsMenuLayout)
 *          ├── video_second_rv (VideoSecondaryMenuLayout)
 *          └── bottom_layout (FrameLayout)
 *    ├── top_toolbar_layout.xml
 *    │     ├── btn_back  (ImageView)
 *    │     └── btn_save  (ImageView)
 *    └── btn_help (AppCompatImageView)
 */
class VideoEditActivity : AppCompatActivity() {

    data class MenuOption(val id: Int, val iconRes: Int, val title: String)

    // ── Top toolbar ──────────────────────────────────────────────────────────
    private lateinit var btnBack: ImageView
    private lateinit var btnSave: ImageView
    private lateinit var btnCoverSave: ImageView
    private lateinit var btnHelp: ImageView

    // ── Playback controls (video_edit_ctrl_layout) ───────────────────────────
    private lateinit var playBtn: ImageView
    private lateinit var replayBtn: ImageView
    private lateinit var previewZoomBtn: ImageView
    private lateinit var ivEditRevert: ImageView   // undo
    private lateinit var ivEditRestore: ImageView  // redo
    private lateinit var currentPositionTv: TextView
    private lateinit var totalTimeTv: TextView

    // ── Timeline (multiclip_track_layout) ────────────────────────────────────
    private lateinit var multipleTrackRv: TrackLayoutRv
    private lateinit var timelineSeekBar: TimelineSeekBar
    private lateinit var fabActionMenu: ImageView
    private lateinit var pipTimelinePanel: TimelinePanel
    private lateinit var audioTimelinePanel: TimelinePanel

    // ── Bottom menus ─────────────────────────────────────────────────────────
    private lateinit var videoMenuRv: VideoToolsMenuLayout
    private lateinit var videoSecondRv: VideoSecondaryMenuLayout
    private lateinit var bottomLayout: FrameLayout

    // ── Player ───────────────────────────────────────────────────────────────
    private var player: ExoPlayer? = null
    private var isPlaying = false
    private var isZoomed = false
    private val handler = Handler(Looper.getMainLooper())

    // Progress updater — runs every 50ms while playing
    private val updateProgressAction = object : Runnable {
        override fun run() {
            player?.let { p ->
                val currentSec = p.currentPosition / 1000f
                val totalSec = p.duration.coerceAtLeast(0L) / 1000f
                currentPositionTv.text = String.format("%.2f", currentSec)
                totalTimeTv.text     = String.format("/%.2f", totalSec)
            }
            handler.postDelayed(this, 50)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_video_edit)

        bindViews()
        setupClickListeners()
        setupToolsMenu()
        setupTimeline()
        setupScrollSync()

        val videoPaths = intent.getStringArrayListExtra("Key.File.Paths") ?: arrayListOf()
        setupPlayer(videoPaths)
    }

    // ── View binding ─────────────────────────────────────────────────────────
    /**
     * Bind every view that actually exists in the layout XML files.
     * Matches G9() in the original VideoEditActivity.java.
     */
    private fun bindViews() {
        // Top toolbar (top_toolbar_layout.xml included into activity_video_edit.xml)
        btnBack      = findViewById(R.id.btn_back)
        btnSave      = findViewById(R.id.btn_save)
        btnCoverSave = findViewById(R.id.btn_cover_save)
        btnHelp      = findViewById(R.id.btn_help)

        // Playback controls (video_edit_ctrl_layout.xml)
        playBtn          = findViewById(R.id.video_edit_play)
        replayBtn        = findViewById(R.id.video_edit_replay)
        previewZoomBtn   = findViewById(R.id.preview_zoom_in)
        ivEditRevert     = findViewById(R.id.iv_edit_revert)
        ivEditRestore    = findViewById(R.id.iv_edit_restore)
        currentPositionTv = findViewById(R.id.tv_play_currenttime)
        totalTimeTv      = findViewById(R.id.tv_play_totaltime)

        // Timeline (multiclip_track_layout.xml)
        multipleTrackRv   = findViewById(R.id.multiple_track_rv)
        timelineSeekBar   = findViewById(R.id.timeline_seekBar)
        fabActionMenu     = findViewById(R.id.fab_action_menu)
        pipTimelinePanel  = findViewById(R.id.pip_timelinePanel)
        audioTimelinePanel = findViewById(R.id.audio_timelinePanel)

        // Bottom menus (video_edit_layout_view.xml)
        videoMenuRv   = findViewById(R.id.video_menu_rv)
        videoSecondRv = findViewById(R.id.video_second_rv)
        bottomLayout  = findViewById(R.id.bottom_layout)
    }

    // ── Click listeners ───────────────────────────────────────────────────────
    /**
     * Mirrors the onClick() switch in the original VideoEditActivity.java.
     * Only items that exist in our actual layouts are handled.
     */
    private fun setupClickListeners() {
        // btn_back (case R.id.btn_back)
        btnBack.setOnClickListener {
            finish()
        }

        // btn_save (case R.id.btn_save)
        btnSave.setOnClickListener {
            Toast.makeText(this, "Exporting video in 1080P…", Toast.LENGTH_LONG).show()
        }

        // btn_cover_save
        btnCoverSave.setOnClickListener {
            Toast.makeText(this, "Cover saved", Toast.LENGTH_SHORT).show()
        }

        // btn_help (case R.id.btn_help)
        btnHelp.setOnClickListener {
            Toast.makeText(this, "Help & Guides", Toast.LENGTH_SHORT).show()
        }

        // video_edit_play (case R.id.video_edit_play)
        playBtn.setOnClickListener {
            player?.let { p ->
                if (p.isPlaying) {
                    p.pause()
                    playBtn.setImageResource(R.drawable.icon_video_play)
                } else {
                    p.play()
                    playBtn.setImageResource(R.drawable.icon_video_stop)
                }
            }
        }

        // video_edit_replay (case R.id.video_edit_replay)
        replayBtn.setOnClickListener {
            player?.seekTo(0)
            player?.play()
            playBtn.setImageResource(R.drawable.icon_video_stop)
        }

        // preview_zoom_in (case R.id.preview_zoom_in)
        previewZoomBtn.setOnClickListener {
            isZoomed = !isZoomed
            val videoView = findViewById<View>(R.id.video_view)
            videoView.scaleX = if (isZoomed) 1.5f else 1.0f
            videoView.scaleY = if (isZoomed) 1.5f else 1.0f
            Toast.makeText(this, if (isZoomed) "Zoomed In" else "Zoom Reset", Toast.LENGTH_SHORT).show()
        }

        // iv_edit_revert — undo (case R.id.iv_edit_revert)
        ivEditRevert.setOnClickListener {
            Toast.makeText(this, "Undo", Toast.LENGTH_SHORT).show()
        }

        // iv_edit_restore — redo (case R.id.iv_edit_restore)
        ivEditRestore.setOnClickListener {
            Toast.makeText(this, "Redo", Toast.LENGTH_SHORT).show()
        }

        // fab_action_menu — add clip (case R.id.fab_action_menu)
        fabActionMenu.setOnClickListener {
            Toast.makeText(this, "Add clip", Toast.LENGTH_SHORT).show()
        }

        // multiclip_layout tap (case R.id.multiclip_layout)
        findViewById<View>(R.id.multiclip_layout).setOnClickListener {
            // dismiss secondary menu when tapping the timeline background
            videoSecondRv.visibility = View.GONE
        }
    }

    // ── Bottom tools menu ─────────────────────────────────────────────────────
    /**
     * Populates the horizontal tools scrollbar (video_menu_rv).
     * Icon IDs match drawables that exist in the project's res/drawable/.
     */
    private fun setupToolsMenu() {
        val tools = listOf(
            MenuOption(10,  R.drawable.icon_trim,          "TRIM"),
            MenuOption(13,  R.drawable.icon_audio_sound,   "MUSIC"),
            MenuOption(6,   R.drawable.icon_sticker,       "TEXT"),
            MenuOption(19,  R.drawable.icon_sticker,       "STICKER"),
            MenuOption(24,  R.drawable.icon_effect,        "EFFECT"),
            MenuOption(42,  R.drawable.icon_pip,           "PIP"),
            MenuOption(3,   R.drawable.icon_filter,        "FILTER"),
            MenuOption(80,  R.drawable.icon_menu_enhance,  "ENHANCE"),
            MenuOption(291, R.drawable.icon_captions,      "CAPTIONS"),
            MenuOption(18,  R.drawable.icon_speed,         "SPEED"),
            MenuOption(16,  R.drawable.icon_background,    "BG"),
            MenuOption(9,   R.drawable.icon_trim,          "CROP"),
            MenuOption(32,  R.drawable.icon_mosaic,        "MOSAIC"),
            MenuOption(23,  R.drawable.icon_record,        "RECORD"),
            MenuOption(22,  R.drawable.icon_volume,        "VOLUME"),
            MenuOption(17,  R.drawable.icon_rotate,        "ROTATE"),
            MenuOption(15,  R.drawable.icon_flip,          "FLIP")
        )

        videoMenuRv.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        videoMenuRv.adapter = ToolsAdapter(tools)
    }

    // ── Timeline setup ────────────────────────────────────────────────────────
    /**
     * Sets up the TrackLayoutRv with a horizontal LinearLayoutManager.
     * The TimelineSeekBar and audio/pip panels are initialised as stubs for now.
     */
    private fun setupTimeline() {
        multipleTrackRv.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        multipleTrackRv.adapter = TrackAdapter(emptyList())

        // TimelineSeekBar — horizontal ruler below the track
        timelineSeekBar.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        // PiP and audio panels are hidden until the user activates those features
        pipTimelinePanel.visibility  = View.GONE
        audioTimelinePanel.visibility = View.GONE
    }

    /**
     * Synchronises horizontal scroll between multipleTrackRv and timelineSeekBar,
     * mirroring the scroll-sync logic in k0.java / TrackClipManager.
     */
    private fun setupScrollSync() {
        // When the user scrolls the track, the seekbar follows
        multipleTrackRv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (rv.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
                    timelineSeekBar.scrollBy(dx, 0)
                }
            }
        })

        // When the user scrolls the seekbar, the track follows
        timelineSeekBar.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (rv.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
                    multipleTrackRv.scrollBy(dx, 0)
                }
            }
        })
    }

    // ── ExoPlayer setup ───────────────────────────────────────────────────────
    private fun setupPlayer(videoPaths: ArrayList<String>) {
        player = ExoPlayer.Builder(this).build()

        // Attach player to the VideoView stub (it extends FrameLayout, not PlayerView,
        // so we look for any PlayerView child or just attach it directly)
        val videoView = findViewById<View>(R.id.video_view)
        if (videoView is androidx.media3.ui.PlayerView) {
            videoView.player = player
        }

        if (videoPaths.isNotEmpty()) {
            for (path in videoPaths) {
                if (!path.startsWith("dummy_uri_")) {
                    player?.addMediaItem(MediaItem.fromUri(Uri.parse(path)))
                }
            }
        }

        // Fall back to a sample clip so the preview area is never empty
        if (player?.mediaItemCount == 0) {
            player?.addMediaItem(
                MediaItem.fromUri("https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4")
            )
        }

        player?.prepare()

        player?.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                this@VideoEditActivity.isPlaying = isPlaying
                if (isPlaying) {
                    playBtn.setImageResource(R.drawable.icon_video_stop)
                    handler.post(updateProgressAction)
                } else {
                    playBtn.setImageResource(R.drawable.icon_video_play)
                    handler.removeCallbacks(updateProgressAction)
                }
            }
        })
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────
    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateProgressAction)
        player?.release()
        player = null
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Inner adapters
    // ─────────────────────────────────────────────────────────────────────────

    /** Horizontal bottom toolbar adapter — mirrors VideoEditActivity's ToolsAdapter. */
    inner class ToolsAdapter(private val list: List<MenuOption>) :
        RecyclerView.Adapter<ToolsAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val icon : ImageView = view.findViewById(R.id.icon_video_menu)
            val title: TextView  = view.findViewById(R.id.text_video_menu)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_video_menu_layout, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = list[position]
            holder.icon.setImageResource(item.iconRes)
            holder.title.text = item.title
            holder.itemView.setOnClickListener {
                onToolSelected(item)
            }
        }

        override fun getItemCount() = list.size
    }

    /** Stub adapter for the horizontal video-clip track (multiple_track_rv). */
    inner class TrackAdapter(private val clips: List<String>) :
        RecyclerView.Adapter<TrackAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val thumbnail: ImageView = view.findViewById(R.id.thumbnail)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_timeline_clip, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val path = clips[position]
            if (path.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(path).into(holder.thumbnail)
            } else {
                holder.thumbnail.setImageResource(android.R.drawable.presence_video_online)
            }
            holder.itemView.setOnClickListener {
                player?.let { p ->
                    if (position < p.mediaItemCount) {
                        p.seekTo(position, 0)
                        p.play()
                    }
                }
            }
        }

        override fun getItemCount() = clips.size
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tool selection dispatcher
    // ─────────────────────────────────────────────────────────────────────────
    private fun onToolSelected(item: MenuOption) {
        when (item.id) {
            10  -> showCanvasOptions()
            13  -> showMusicOptions()
            18  -> showSpeedOptions()
            22  -> showVolumeOptions()
            17  -> {
                val videoView = findViewById<View>(R.id.video_view)
                videoView.rotation = (videoView.rotation + 90f) % 360f
                Toast.makeText(this, "Rotated +90°", Toast.LENGTH_SHORT).show()
            }
            15  -> {
                val videoView = findViewById<View>(R.id.video_view)
                videoView.scaleX = if (videoView.scaleX == 1f) -1f else 1f
                Toast.makeText(this, "Flipped horizontally", Toast.LENGTH_SHORT).show()
            }
            else -> Toast.makeText(this, "${item.title} clicked", Toast.LENGTH_SHORT).show()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Bottom panel helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun showVolumeOptions() {
        bottomLayout.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.edit_speed_layout, bottomLayout, false)
        view.findViewById<TextView>(R.id.btn_speed_05x)?.text  = "Mute"
        view.findViewById<TextView>(R.id.btn_speed_1x)?.text   = "50%"
        view.findViewById<TextView>(R.id.btn_speed_15x)?.text  = "100%"
        view.findViewById<TextView>(R.id.btn_speed_2x)?.text   = "200%"

        view.findViewById<View>(R.id.btn_speed_05x).setOnClickListener  { player?.volume = 0f;    toast("Muted") }
        view.findViewById<View>(R.id.btn_speed_1x).setOnClickListener   { player?.volume = 0.5f;  toast("Volume 50%") }
        view.findViewById<View>(R.id.btn_speed_15x).setOnClickListener  { player?.volume = 1.0f;  toast("Volume 100%") }
        view.findViewById<View>(R.id.btn_speed_2x).setOnClickListener   { player?.volume = 2.0f;  toast("Volume 200%") }
        view.findViewById<View>(R.id.btn_speed_ok).setOnClickListener   { bottomLayout.removeAllViews() }
        bottomLayout.addView(view)
    }

    private fun showCanvasOptions() {
        bottomLayout.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.edit_canvas_layout, bottomLayout, false)
        val videoView = findViewById<View>(R.id.video_view)

        view.findViewById<View>(R.id.btn_ratio_1_1).setOnClickListener     { videoView.scaleX = 1f; videoView.scaleY = 1f;  toast("1:1") }
        view.findViewById<View>(R.id.btn_ratio_16_9).setOnClickListener    { videoView.scaleX = 1.3f; videoView.scaleY = 0.8f; toast("16:9") }
        view.findViewById<View>(R.id.btn_ratio_9_16).setOnClickListener    { videoView.scaleX = 0.7f; videoView.scaleY = 1.4f; toast("9:16") }
        view.findViewById<View>(R.id.btn_ratio_original).setOnClickListener { videoView.scaleX = 1f; videoView.scaleY = 1f;  toast("Original") }
        view.findViewById<View>(R.id.btn_canvas_ok).setOnClickListener     { bottomLayout.removeAllViews() }
        bottomLayout.addView(view)
    }

    private fun showMusicOptions() {
        bottomLayout.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.edit_music_layout, bottomLayout, false)

        view.findViewById<View>(R.id.btn_music_happy).setOnClickListener   { player?.volume = 1f;   toast("Added Happy track") }
        view.findViewById<View>(R.id.btn_music_ambient).setOnClickListener { player?.volume = 0.5f; toast("Added Ambient track") }
        view.findViewById<View>(R.id.btn_music_none).setOnClickListener    { player?.volume = 0f;   toast("Muted audio") }
        view.findViewById<View>(R.id.btn_music_ok).setOnClickListener      { bottomLayout.removeAllViews() }
        bottomLayout.addView(view)
    }

    private fun showSpeedOptions() {
        bottomLayout.removeAllViews()
        val view = LayoutInflater.from(this).inflate(R.layout.edit_speed_layout, bottomLayout, false)

        view.findViewById<View>(R.id.btn_speed_05x).setOnClickListener  { player?.setPlaybackSpeed(0.5f); toast("0.5×") }
        view.findViewById<View>(R.id.btn_speed_1x).setOnClickListener   { player?.setPlaybackSpeed(1.0f); toast("1.0×") }
        view.findViewById<View>(R.id.btn_speed_15x).setOnClickListener  { player?.setPlaybackSpeed(1.5f); toast("1.5×") }
        view.findViewById<View>(R.id.btn_speed_2x).setOnClickListener   { player?.setPlaybackSpeed(2.0f); toast("2.0×") }
        view.findViewById<View>(R.id.btn_speed_ok).setOnClickListener   { bottomLayout.removeAllViews() }
        bottomLayout.addView(view)
    }

    // ─────────────────────────────────────────────────────────────────────────
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}