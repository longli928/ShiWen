package app.errang.com.poems.poems.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import app.zengpu.com.utilskit.utils.AppLog
import java.util.Timer
import java.util.TimerTask

/**
 * 朗读音频播放器（jadx 蓝本：app/errang/com/poems/a/e.java）。
 *
 * 交互与原实现一致：播放/暂停按钮互斥显示，进度条 200ms 刷新，拖动进度条时暂停、松手后跳转续播。
 */
class AudioPlayer(
    context: Context,
    path: String,
    private val seekBar: SeekBar,
    private val playButton: Button,
    private val pauseButton: Button
) : MediaPlayer.OnCompletionListener, View.OnClickListener, SeekBar.OnSeekBarChangeListener {

    private var player: MediaPlayer? = MediaPlayer.create(context, Uri.parse(path))
    private var duration: Int = player?.duration ?: 0
    private var progress: Int = 0
    private var timer: Timer? = Timer()
    private var task: TimerTask? = null
    private val handler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: android.os.Message) {
            if (msg.what == 0) {
                player?.let { progress = it.currentPosition }
                if (progress >= 0) seekBar.progress = progress
            }
        }
    }

    init {
        seekBar.max = duration
        seekBar.progress = progress
        player?.setOnCompletionListener(this)
        seekBar.setOnSeekBarChangeListener(this)
        seekBar.visibility = View.VISIBLE
        pauseButton.visibility = View.VISIBLE
        playButton.setOnClickListener(this)
        pauseButton.setOnClickListener(this)
        task = object : TimerTask() {
            override fun run() {
                val p = player ?: return
                if (!p.isPlaying || seekBar.isPressed) return
                handler.sendEmptyMessage(0)
            }
        }
        timer?.schedule(task, 0L, 200L)
    }

    /** 原 a()：从上次位置继续播放。 */
    fun play() {
        player?.let {
            it.seekTo(progress)
            seekBar.progress = progress
            it.start()
        }
    }

    /** 原 b()：暂停并记录位置。 */
    fun pause() {
        player?.let {
            it.pause()
            progress = it.currentPosition
        }
    }

    /** 原 c()：释放播放器与定时器。 */
    fun release() {
        timer?.cancel()
        timer = null
        task = null
        player?.let {
            try {
                if (it.isPlaying) it.stop()
                it.release()
            } catch (e: IllegalStateException) {
                AppLog.e("MyAudioPlayer", e.toString())
            }
        }
        player = null
    }

    override fun onClick(view: View) {
        if (view === playButton) {
            play()
            playButton.visibility = View.GONE
            pauseButton.visibility = View.VISIBLE
        }
        if (view === pauseButton) {
            pause()
            playButton.visibility = View.VISIBLE
            pauseButton.visibility = View.GONE
        }
    }

    override fun onCompletion(mp: MediaPlayer?) {
        progress = 0
        seekBar.progress = progress
        playButton.visibility = View.VISIBLE
        pauseButton.visibility = View.GONE
    }

    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = Unit

    override fun onStartTrackingTouch(seekBar: SeekBar?) {
        playButton.visibility = View.VISIBLE
        pauseButton.visibility = View.GONE
        pause()
    }

    override fun onStopTrackingTouch(seekBar: SeekBar?) {
        progress = seekBar?.progress ?: 0
        playButton.visibility = View.GONE
        pauseButton.visibility = View.VISIBLE
        play()
    }
}
