package com.example.pattern_test

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.sqrt

class PatternView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // 通常時のドットを描画するためのペイント
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        style = Paint.Style.FILL
    }

    // 選択されたドットを描画するためのペイント
    private val selectedDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLUE
        style = Paint.Style.FILL
    }

    // ドットを結ぶ線を描画するためのペイント
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLUE
        style = Paint.Style.STROKE
        strokeWidth = 12f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    // 全てのドットのリスト
    private val dots = mutableListOf<Dot>()
    // ユーザーが選択（なぞった）したドットのリスト
    private val selectedDots = mutableListOf<Dot>()
    
    // 現在のタッチ座標（描画中の線の先端用）
    private var currentX = 0f
    private var currentY = 0f
    // 現在パターンを描画中かどうか
    private var isDrawing = false

    // ドットデータクラス
    private data class Dot(val id: Int, val x: Float, val y: Float)

    // ドットのサイズが大きく＆小さくなった際の処理
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        setupDots()
    }

    private fun setupDots() {
        dots.clear()
        val padding = width / 6f
        // パターンViewの横縦小さい方に合わせてコンテンツW/Hを合わせ正方形に
        val contentWH = (if (width < height)  width else height) - padding * 2

        // ドット幅
        val spaceInt = contentWH / 2

        // mutableListに隙間を開けたドットを作成
        for (i in 0 until 3) {
            for (j in 0 until 3) {
                val x = padding + j * spaceInt
                val y = padding + i * spaceInt
                dots.add(Dot(i * 3 + j, x, y))
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. 選択されたドット同士を線で結ぶ
        if (selectedDots.isNotEmpty()) {
            for (i in 0 until selectedDots.size - 1) {
                val d1 = selectedDots[i]
                val d2 = selectedDots[i + 1]
                canvas.drawLine(d1.x, d1.y, d2.x, d2.y, linePaint)
            }

            // 2. 最後に選択されたドットから現在のタッチ位置まで線を引く
            if (isDrawing) {
                val lastDot = selectedDots.last()
                if (currentY > 0 && currentX > 0){
                    canvas.drawLine(lastDot.x, lastDot.y, currentX, currentY, linePaint)
                }
            }
        }

        // 3. ドットを描画する
        val dotRadius = 30f
        val selectedDotRadius = 40f
        for (dot in dots) {
            if (selectedDots.contains(dot)) {
                // 選択されているドットは少し大きく青色で描画
                canvas.drawCircle(dot.x, dot.y, selectedDotRadius, selectedDotPaint)
            } else {
                // 未選択のドットはグレーで描画
                canvas.drawCircle(dot.x, dot.y, dotRadius, dotPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                // タッチ開始時にパターンをリセット
                resetPattern()
                checkDot(event.x, event.y)
                isDrawing = true
                invalidate() // 再描画を要求
            }
            MotionEvent.ACTION_MOVE -> {
                // 移動中に現在の座標を更新し、近くにドットがあるかチェック
                currentX = event.x
                currentY = event.y
                checkDot(event.x, event.y)
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                // 指を離した時に描画を終了し、結果を通知
                isDrawing = false
                performClick() // アクセシビリティ対応
                invalidate()
                currentX = -1f
                currentY = -1f
                
                // 確定したパターンをリスナーに通知
                val pattern = selectedDots.map { it.id }
                onPatternListener?.onPatternEntered(pattern)
            }
        }
        return true
    }

    /**
     * アクセシビリティ用のクリック処理。
     */
    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    /**
     * 指定された座標の近くに未選択のドットがあるか判定し、あれば選択リストに追加する。
     */
    private fun checkDot(x: Float, y: Float) {
        val threshold = 80f // ドットに反応する距離（当たり判定）
        for (dot in dots) {
            // 2点間の距離を計算
            val dist = sqrt(((dot.x - x) * (dot.x - x) + (dot.y - y) * (dot.y - y)).toDouble()).toFloat()
            if (dist < threshold && !selectedDots.contains(dot)) {
                selectedDots.add(dot)
                break
            }
        }
    }

    /**
     * パターンをリセットする。
     */
    fun resetPattern() {
        selectedDots.clear()
        invalidate()
    }

    /**
     * パターン入力完了を通知するためのリスナー。
     */
    interface OnPatternListener {
        fun onPatternEntered(pattern: List<Int>)
    }

    private var onPatternListener: OnPatternListener? = null

    /**
     * リスナーを登録する。
     */
    fun setOnPatternListener(listener: OnPatternListener) {
        this.onPatternListener = listener
    }
}
