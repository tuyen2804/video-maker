package videoeditor.videomaker.videoeditorforyoutube

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.ArrayList
import com.hlt.videomaker.R
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions

class VideoSelectActivity : AppCompatActivity() {

    data class MediaItem(val uri: String, val isVideo: Boolean, val duration: String)

    private val mediaList = ArrayList<MediaItem>()
    private val selectedItems = ArrayList<MediaItem>()

    private lateinit var mediaAdapter: MediaAdapter
    private lateinit var cartAdapter: CartAdapter
    private lateinit var photoListRv: RecyclerView
    private lateinit var selectedItemsRv: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_video_select)

        photoListRv = findViewById(R.id.photo_list)
        selectedItemsRv = findViewById(R.id.selected_items_rv)

        findViewById<View>(R.id.wallBackImageView).setOnClickListener { finish() }

        // Setup Media List RecyclerView
        photoListRv.layoutManager = GridLayoutManager(this, 3)
        mediaAdapter = MediaAdapter()
        photoListRv.adapter = mediaAdapter

        // Setup Selected Items Cart RecyclerView
        selectedItemsRv.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        cartAdapter = CartAdapter()
        selectedItemsRv.adapter = cartAdapter

        findViewById<View>(R.id.btn_next).setOnClickListener {
            if (selectedItems.isEmpty()) {
                Toast.makeText(this, "Please select at least one video", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, VideoEditActivity::class.java)
            val uris = ArrayList(selectedItems.map { it.uri })
            intent.putStringArrayListExtra("Key.File.Paths", uris)
            startActivity(intent)
            finish()
        }

        checkStoragePermission()
    }

    private fun checkStoragePermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), 100)
        } else {
            loadVideos()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadVideos()
        } else {
            Toast.makeText(this, "Permission Denied", Toast.LENGTH_SHORT).show()
            // Load dummy items for demo/testing if permission denied
            loadDummyMedia()
        }
    }

    private fun loadVideos() {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DURATION
        )

        val query = contentResolver.query(collection, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")
        query?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val durationMs = cursor.getLong(durationColumn)
                val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id).toString()

                val durationSec = durationMs / 1000
                val min = durationSec / 60
                val sec = durationSec % 60
                val durationStr = String.format("%02d:%02d", min, sec)

                mediaList.add(MediaItem(contentUri, true, durationStr))
            }
        }

        if (mediaList.isEmpty()) {
            loadDummyMedia()
        } else {
            mediaAdapter.notifyDataSetChanged()
        }
    }

    private fun loadDummyMedia() {
        for (i in 1..15) {
            mediaList.add(MediaItem("dummy_uri_$i", true, "00:15"))
        }
        mediaAdapter.notifyDataSetChanged()
    }

    inner class MediaAdapter : RecyclerView.Adapter<MediaAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val thumbnail: ImageView = view.findViewById(R.id.thumbnail)
            val duration: TextView = view.findViewById(R.id.duration)
            val checkbox: CheckBox = view.findViewById(R.id.checkbox)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_gallery_media, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = mediaList[position]
            holder.duration.text = item.duration
            holder.checkbox.isChecked = selectedItems.contains(item)

            if (item.uri.startsWith("dummy_uri_")) {
                // Load android default video placeholder icon or colored background for dummy data
                Glide.with(holder.thumbnail.context)
                    .load(android.R.drawable.presence_video_online)
                    .apply(RequestOptions().placeholder(android.R.color.darker_gray))
                    .into(holder.thumbnail)
            } else {
                // Load actual video thumbnail from MediaStore URI using Glide
                Glide.with(holder.thumbnail.context)
                    .load(item.uri)
                    .apply(RequestOptions().placeholder(android.R.color.darker_gray))
                    .into(holder.thumbnail)
            }

            holder.itemView.setOnClickListener {
                if (selectedItems.contains(item)) {
                    selectedItems.remove(item)
                } else {
                    selectedItems.add(item)
                }
                notifyItemChanged(position)
                cartAdapter.notifyDataSetChanged()
            }
        }

        override fun getItemCount(): Int = mediaList.size
    }

    inner class CartAdapter : RecyclerView.Adapter<CartAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val thumbnail: ImageView = view.findViewById(R.id.thumbnail)
            val btnRemove: ImageView = view.findViewById(R.id.btn_remove)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_selected_cart, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = selectedItems[position]

            if (item.uri.startsWith("dummy_uri_")) {
                Glide.with(holder.thumbnail.context)
                    .load(android.R.drawable.presence_video_online)
                    .apply(RequestOptions().placeholder(android.R.color.darker_gray))
                    .into(holder.thumbnail)
            } else {
                Glide.with(holder.thumbnail.context)
                    .load(item.uri)
                    .apply(RequestOptions().placeholder(android.R.color.darker_gray))
                    .into(holder.thumbnail)
            }

            holder.btnRemove.setOnClickListener {
                selectedItems.remove(item)
                mediaAdapter.notifyDataSetChanged()
                notifyDataSetChanged()
            }
        }

        override fun getItemCount(): Int = selectedItems.size
    }
}