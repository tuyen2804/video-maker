package videoeditor.videomaker.videoeditorforyoutube

import android.os.Bundle
import android.content.Intent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.hlt.videomaker.R

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        val addProjectLayout = findViewById<View>(R.id.add_project_layout)
        addProjectLayout.setOnClickListener {
            val intent = Intent(this, VideoSelectActivity::class.java)
            startActivity(intent)
        }
    }
}
