package com.example.pattern_test

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.launch
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isEmpty
import androidx.core.view.isVisible
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.lifecycleScope
import com.example.pattern_test.databinding.ActivityAuthBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

val Context.dataStore by preferencesDataStore(name = "setting")

object PreferencesKeys{
    val PIN_CODE_HASH = stringPreferencesKey("pin_code_hash")
}

class AuthActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAuthBinding

    // デバッグ用の固定パスワード (ハッシュ化済み)
//    private val debugPinHash = "1234".sha256()

    // パターン設定時の1回目のハッシュ
    private var firstInputHash = ""

    // 現在のモード（設定か認証か）を保持
    private var isSettingMode = false
    private var isConfirming = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 起動時の初期化
        var savedHash = ""
        lifecycleScope.launch {
            savedHash = getHashedPin().first()
            Log.d("AuthActivity", "savedHash: $savedHash")
            isSettingMode = savedHash.isEmpty()

            updateSubText(if (isSettingMode) "パターンを設定してください" else "パターンを入力してください")
            binding.patternView.visibility = View.VISIBLE
        }

        binding.patternView.setOnPatternListener(object : PatternView.OnPatternListener {
            override fun onPatternEntered(pattern: List<Int>) {
                if (pattern.size < 4) {
                    updateSubText("少なくとも4つの点を結んでください")
                    return
                }

                val inputHash = pattern.joinToString("").sha256()

                if (isSettingMode) {
                    handleRegistration(inputHash)
                } else {
                    handleAuthentication(inputHash, savedHash)
                }
            }
        })
        binding.patternView.visibility = View.GONE

    }

    /**
     * 新規登録時のロジック
     */
    private fun handleRegistration(inputHash: String) {
        if (!isConfirming) {
            firstInputHash = inputHash
            isConfirming = true
            updateSubText("もう一度入力してください")
        } else {
            if (firstInputHash == inputHash) {
                updateSubText("パターンを設定しました")
                navigateToMain(inputHash)
            } else {
                updateSubText("パターンが一致しません。最初からやり直してください")
                isConfirming = false
            }
        }
    }

    /**
     * 認証時のロジック
     */
    private fun handleAuthentication(inputHash: String, savedHash: String) {
        // 保存されたハッシュと比較
        if (inputHash == savedHash) {
            updateSubText("認証成功")
            navigateToMain(null)
        } else {
            updateSubText("認証に失敗しました。もう一度入力してください")
        }
    }

    private fun updateSubText(message: String) {
        binding.ptnMessageText.text = message
    }

    private fun navigateToMain(newHash: String?) {
        val i = Intent(this, MainActivity::class.java)
        if (!newHash.isNullOrBlank()) {
            Log.d("AuthActivity", "save Hash:$newHash")
            lifecycleScope.launch { saveHashedPin(newHash) }
        }
        startActivity(i)
        finish()
    }

    private suspend fun saveHashedPin(hashedPin: String) {
        dataStore.edit { settings ->
            settings[PreferencesKeys.PIN_CODE_HASH] = hashedPin
            Log.d("AuthActivity", "save Hash:$hashedPin")
        }
    }

    private fun getHashedPin(): Flow<String> =
        dataStore.data.map { setting ->
            setting[PreferencesKeys.PIN_CODE_HASH] ?: ""
        }
}

fun String.sha256(): String = MessageDigest.getInstance("SHA-256")
    .digest(this.toByteArray())
    .joinToString("") { "%02x".format(it) }
