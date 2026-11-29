package com.example.mygame.android

import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.badlogic.gdx.backends.android.AndroidFragmentApplication
import com.example.mobile_programming.presentation.game.GameViewModel
import com.example.mygame.MainGame
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class AndroidLauncher : FragmentActivity(), AndroidFragmentApplication.Callbacks {
    private val model: GameViewModel by viewModel()
    private val pressedGameKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Арена принимает физические клавиши, для ввода текста используются другие экраны.
        window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        installKeyboardCallback()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = exit()
        })
        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                replace(android.R.id.content, ArenaFragment())
            }
        }
    }

    private fun installKeyboardCallback() {
        val original = window.callback ?: return
        window.callback = object : Window.Callback by original {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                handleGameKey(event) || original.dispatchKeyEvent(event)
        }
    }

    private fun handleGameKey(event: KeyEvent): Boolean {
        if (event.keyCode !in GAME_KEYS) return false
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) {
            return false
        }
        if (arena()?.forwardGameKey(event) != true) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            pressedGameKeys.add(event.keyCode)
        } else {
            pressedGameKeys.remove(event.keyCode)
        }
        return true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) releaseGameKeys()
    }

    override fun onPause() {
        releaseGameKeys()
        super.onPause()
    }

    private fun arena(): ArenaFragment? =
        supportFragmentManager.findFragmentById(android.R.id.content) as? ArenaFragment

    private fun releaseGameKeys() {
        if (pressedGameKeys.isEmpty()) return
        val arena = arena()
        val time = SystemClock.uptimeMillis()
        for (key in pressedGameKeys) {
            arena?.forwardGameKey(KeyEvent(time, time, KeyEvent.ACTION_UP, key, 0))
        }
        pressedGameKeys.clear()
    }

    override fun exit() {
        model.saveOnExit()
        finish()
    }

    private companion object {
        val GAME_KEYS = setOf(
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_P,
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_F3
        )
    }
}

class ArenaFragment : AndroidFragmentApplication() {
    private val model: GameViewModel by activityViewModel()

    internal fun forwardGameKey(event: KeyEvent): Boolean {
        val surface = view ?: return false
        getInput().onKey(surface, event.keyCode, event)
        return true
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val viewModel = model
        val game = MainGame(
            roundDurationSeconds = viewModel.roundDurationSeconds,
            onRoundChanged = viewModel::onRoundChanged,
            startInArena = true
        )
        return initializeForView(game, AndroidApplicationConfiguration().apply {
            useImmersiveMode = true
        })
    }
}
