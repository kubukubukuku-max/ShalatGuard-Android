package com.kubukubukuku.shalatguard.overlay

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.kubukubukuku.shalatguard.R
import com.kubukubukuku.shalatguard.domain.EmergencyReasonValidator
import java.util.Locale

/**
 * Full-screen WindowManager overlay built with native Android Views so it never freezes
 * inside a Service and avoids AccessibilityService conflicts with banking apps.
 *
 * Intentionally omits FLAG_KEEP_SCREEN_ON so the display obeys device screen timeout
 * and Power button to save battery while staying locked when woken again.
 */
class BlockOverlayManager(
    private val context: Context,
    private val onTimerFinished: () -> Unit,
    private val onEmergencyPauseStarted: (reason: String, durationMinutes: Int, resumeAtMillis: Long) -> Unit,
    private val onEmergencyPauseEnded: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: InterceptBackFrameLayout? = null
    private var countdownTextView: TextView? = null
    private var emergencyButton: Button? = null
    private var emergencyUsedStatusView: TextView? = null
    private var endTimeMillis: Long = 0L
    private var isSessionActive = false
    private var isViewAttachedToWindow = false
    private var allowCallAndAlarmBypass = true
    private var hasUsedEmergencyPause = false
    private var isInEmergencyPause = false
    private var emergencyPauseUntilMillis = 0L
    private var audioModeListener: Any? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isSessionActive) return
            val now = System.currentTimeMillis()
            val remainingMs = endTimeMillis - now
            if (remainingMs <= 0L) {
                countdownTextView?.text = "00:00"
                dismiss()
                onTimerFinished()
                return
            }

            if (isInEmergencyPause && now >= emergencyPauseUntilMillis) {
                isInEmergencyPause = false
                emergencyButton?.visibility = View.GONE
                emergencyUsedStatusView?.visibility = View.VISIBLE
                onEmergencyPauseEnded()
                sendUnderlyingAppToHomeScreen()
            }

            countdownTextView?.text = formatDuration(remainingMs)
            syncAttachmentWithCallOrPause(now)
            mainHandler.postDelayed(this, 1000L)
        }
    }

    fun show(
        prayerName: String,
        subtitle: String,
        endTimeMillis: Long,
        isTestMode: Boolean,
        allowCallAndAlarmBypass: Boolean = true,
    ) {
        this.endTimeMillis = endTimeMillis
        this.allowCallAndAlarmBypass = allowCallAndAlarmBypass
        this.hasUsedEmergencyPause = false
        this.isInEmergencyPause = false
        this.emergencyPauseUntilMillis = 0L
        dismissInternal()

        val palette = resolvePalette()
        val root = InterceptBackFrameLayout(context).apply {
            setBackgroundColor(palette.background)
            isFocusable = true
            isFocusableInTouchMode = true
            isClickable = true
        }

        // Main lock-screen content wrapped in centered container for phone & tablet support
        val mainScroll = ScrollView(context).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        val outerCenter = FrameLayout(context).apply {
            setPadding(dp(24), dp(48), dp(24), dp(36))
        }

        val contentColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                dp(520).coerceAtMost(context.resources.displayMetrics.widthPixels - dp(48)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val badgeText = TextView(context).apply {
            text = if (isTestMode) "MODE UJI COBA • 30 DETIK" else "WAKTU SHALAT TELAH TIBA"
            setTextColor(palette.badgeText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = roundedRect(palette.badgeBackground, dp(24))
        }

        val iconBadge = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84)).apply {
                topMargin = dp(24)
            }
            background = roundedRect(palette.surfaceCard, dp(42), palette.border)
            val iconView = ImageView(context).apply {
                setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_mosque_crescent))
                setColorFilter(palette.accent)
                layoutParams = FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER)
            }
            addView(iconView)
        }

        val titleView = TextView(context).apply {
            text = if (isTestMode) "Tes Layar Blokir" else formatPrayerTitle(prayerName)
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(20)
            }
        }

        val subtitleView = TextView(context).apply {
            text = subtitle
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10)
            }
        }

        val timerCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = roundedRect(palette.surfaceCard, dp(24), palette.border)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(28)
            }
        }

        val timerLabel = TextView(context).apply {
            text = "Sisa Waktu Fokus Ibadah"
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
        }

        val timerValue = TextView(context).apply {
            text = formatDuration((endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L))
            setTextColor(palette.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 52f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(6)
            }
        }
        countdownTextView = timerValue

        val batteryHint = TextView(context).apply {
            text = "Anda dapat menekan tombol Power atau membiarkan layar redup untuk menghemat baterai."
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(12)
            }
        }

        timerCard.addView(timerLabel)
        timerCard.addView(timerValue)
        timerCard.addView(batteryHint)

        val emergencyOverlay = buildEmergencyDialogOverlay(palette) {
            root.requestFocus()
        }

        val emergencyBtn = Button(context).apply {
            text = "Akses Darurat"
            isAllCaps = false
            setTextColor(palette.dangerText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = roundedRect(palette.surfaceCard, dp(16), palette.dangerBorder)
            setPadding(dp(24), dp(14), dp(24), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(28)
            }
            setOnClickListener {
                if (!hasUsedEmergencyPause) {
                    emergencyOverlay.visibility = View.VISIBLE
                }
            }
        }
        emergencyButton = emergencyBtn

        val statusView = TextView(context).apply {
            text = "Akses darurat (1x) sudah digunakan pada sesi ini. Layar terbuka otomatis saat waktu selesai."
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = roundedRect(palette.surfaceCard, dp(14), palette.border)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(24)
            }
        }
        emergencyUsedStatusView = statusView

        contentColumn.addView(badgeText)
        contentColumn.addView(iconBadge)
        contentColumn.addView(titleView)
        contentColumn.addView(subtitleView)
        contentColumn.addView(timerCard)
        contentColumn.addView(emergencyBtn)
        contentColumn.addView(statusView)

        outerCenter.addView(contentColumn)
        mainScroll.addView(outerCenter)

        root.addView(mainScroll)
        root.addView(emergencyOverlay)

        rootView = root
        isSessionActive = true
        registerAudioModeListenerIfSupported()
        sendUnderlyingAppToHomeScreen()
        syncAttachmentWithCallOrPause(System.currentTimeMillis())

        mainHandler.removeCallbacks(tickRunnable)
        mainHandler.post(tickRunnable)
    }

    fun refreshTickNow() {
        if (!isSessionActive) return
        mainHandler.removeCallbacks(tickRunnable)
        mainHandler.post(tickRunnable)
    }

    fun dismiss() {
        dismissInternal()
    }

    private fun dismissInternal() {
        mainHandler.removeCallbacks(tickRunnable)
        unregisterAudioModeListenerIfSupported()
        isSessionActive = false
        isInEmergencyPause = false
        emergencyPauseUntilMillis = 0L
        hasUsedEmergencyPause = false
        countdownTextView = null
        emergencyButton = null
        emergencyUsedStatusView = null
        detachViewSafely()
        rootView = null
    }

    private fun syncAttachmentWithCallOrPause(nowMillis: Long) {
        if (!isSessionActive) return
        val inEmergencyPause = isInEmergencyPause && (nowMillis < emergencyPauseUntilMillis)
        val shouldSuspend = isCallModeActive() || inEmergencyPause
        if (shouldSuspend) {
            if (isViewAttachedToWindow) {
                detachViewSafely()
            }
        } else {
            if (hasUsedEmergencyPause) {
                emergencyButton?.visibility = View.GONE
                emergencyUsedStatusView?.visibility = View.VISIBLE
            }
            if (!isViewAttachedToWindow) {
                attachViewSafely()
            }
        }
    }

    private fun attachViewSafely() {
        val view = rootView ?: return
        if (isViewAttachedToWindow || view.isAttachedToWindow) {
            isViewAttachedToWindow = true
            return
        }
        runCatching {
            windowManager.addView(view, createWindowLayoutParams())
            isViewAttachedToWindow = true
            view.requestFocus()
        }
    }

    private fun detachViewSafely() {
        val view = rootView ?: return
        runCatching {
            if (view.isAttachedToWindow || isViewAttachedToWindow) {
                windowManager.removeViewImmediate(view)
            }
        }
        isViewAttachedToWindow = false
    }

    private fun isCallModeActive(): Boolean {
        if (!allowCallAndAlarmBypass) return false
        val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        return mode == AudioManager.MODE_RINGTONE ||
            mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION
    }

    private fun registerAudioModeListenerIfSupported() {
        if (!allowCallAndAlarmBypass) return
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = AudioManager.OnModeChangedListener { _ ->
                mainHandler.post { refreshTickNow() }
            }
            audioModeListener = listener
            runCatching {
                manager.addOnModeChangedListener(ContextCompat.getMainExecutor(context), listener)
            }
        }
    }

    private fun unregisterAudioModeListenerIfSupported() {
        val listener = audioModeListener ?: return
        val manager = audioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager != null) {
            @Suppress("UNCHECKED_CAST")
            runCatching {
                manager.removeOnModeChangedListener(listener as AudioManager.OnModeChangedListener)
            }
        }
        audioModeListener = null
    }

    private fun formatPrayerTitle(prayerName: String): String {
        return if (prayerName.startsWith("Shalat", ignoreCase = true)) {
            "Saatnya $prayerName"
        } else {
            "Saatnya Shalat $prayerName"
        }
    }

    private fun sendUnderlyingAppToHomeScreen() {
        if (isCallModeActive()) return
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching {
            context.startActivity(homeIntent)
        }
        mainHandler.postDelayed({
            if (isSessionActive && !isCallModeActive()) {
                pauseActiveMediaIfPlaying()
            }
        }, 400L)
    }

    private fun pauseActiveMediaIfPlaying() {
        val manager = audioManager ?: return
        if (!manager.isMusicActive) return
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
            val result = manager.requestAudioFocus(focusRequest)
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                mainHandler.postDelayed({
                    runCatching { manager.abandonAudioFocusRequest(focusRequest) }
                }, 600L)
            }
        }
    }

    private fun buildEmergencyDialogOverlay(
        palette: OverlayPalette,
        onCancelled: () -> Unit,
    ): FrameLayout {
        val backdrop = FrameLayout(context).apply {
            setBackgroundColor(Color.argb(180, 18, 14, 10))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val dialogScroll = ScrollView(context).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        val dialogCenter = FrameLayout(context)

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedRect(palette.dialogSurface, dp(24), palette.border)
            setPadding(dp(22), dp(22), dp(22), dp(20))
            isClickable = true
            layoutParams = FrameLayout.LayoutParams(
                dp(460).coerceAtMost(context.resources.displayMetrics.widthPixels - dp(48)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val headerTitle = TextView(context).apply {
            text = "Akses Darurat (Sementara)"
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
        }

        val headerBody = TextView(context).apply {
            text = "Layar akan otomatis terkunci kembali setelah jeda darurat selesai (maks. 1x per sesi)."
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setLineSpacing(dp(3).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(6)
            }
        }

        val errorLabel = TextView(context).apply {
            setTextColor(palette.dangerText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10)
            }
        }

        val counterLabel = TextView(context).apply {
            text = "0 / ${EmergencyReasonValidator.MIN_LENGTH} karakter"
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(6)
            }
        }

        val reasonInput = EditText(context).apply {
            hint = "Tulis alasan darurat yang jelas (min. ${EmergencyReasonValidator.MIN_LENGTH} karakter)..."
            setHintTextColor(palette.textSecondary)
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedRect(palette.surfaceCard, dp(12), palette.border)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(14)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val normalizedLen = (s?.toString() ?: "")
                        .trim()
                        .replace(Regex("\\s+"), " ")
                        .length
                    counterLabel.text = "$normalizedLen / ${EmergencyReasonValidator.MIN_LENGTH} karakter"
                    errorLabel.visibility = View.GONE
                }
            })
        }

        val durationLabel = TextView(context).apply {
            text = "Pilih durasi jeda darurat (wajib dipilih):"
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(14)
            }
        }

        var selectedDurationMinutes: Int? = null
        val durationButtons = mutableListOf<Pair<Int, Button>>()

        fun updateDurationPillStyles() {
            durationButtons.forEach { (minutes, btn) ->
                val isSelected = selectedDurationMinutes == minutes
                btn.background = if (isSelected) {
                    roundedRect(palette.accent, dp(20))
                } else {
                    roundedRect(palette.surfaceCard, dp(20), palette.border)
                }
                btn.setTextColor(if (isSelected) palette.accentOn else palette.textPrimary)
                btn.typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }

        val durationRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(8)
            }
        }

        (1..5).forEachIndexed { index, minutes ->
            val pillBtn = Button(context).apply {
                text = "$minutes mnt"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(palette.textPrimary)
                background = roundedRect(palette.surfaceCard, dp(20), palette.border)
                setPadding(dp(4), dp(10), dp(4), dp(10))
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f,
                ).apply {
                    if (index > 0) marginStart = dp(6)
                }
                setOnClickListener {
                    selectedDurationMinutes = minutes
                    errorLabel.visibility = View.GONE
                    updateDurationPillStyles()
                }
            }
            durationButtons.add(minutes to pillBtn)
            durationRow.addView(pillBtn)
        }

        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(16)
            }
        }

        val cancelBtn = Button(context).apply {
            text = "Batal"
            isAllCaps = false
            setTextColor(palette.textSecondary)
            background = roundedRect(palette.surfaceCard, dp(12), palette.border)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener {
                hideKeyboard(reasonInput)
                errorLabel.visibility = View.GONE
                backdrop.visibility = View.GONE
                onCancelled()
            }
        }

        val confirmBtn = Button(context).apply {
            text = "Mulai Jeda Darurat"
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedRect(palette.dangerBorder, dp(12))
            setPadding(dp(18), dp(10), dp(18), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = dp(10)
            }
            setOnClickListener {
                val validation = EmergencyReasonValidator.validate(reasonInput.text?.toString() ?: "")
                if (!validation.isValid) {
                    errorLabel.text = validation.errorMessage ?: "Alasan darurat belum valid."
                    errorLabel.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                val selectedMinutes = selectedDurationMinutes
                if (selectedMinutes == null) {
                    errorLabel.text = "Pilih durasi jeda darurat terlebih dahulu (1-5 menit)."
                    errorLabel.visibility = View.VISIBLE
                    return@setOnClickListener
                }

                val now = System.currentTimeMillis()
                val pauseUntil = minOf(now + selectedMinutes * 60_000L, endTimeMillis)
                hasUsedEmergencyPause = true
                isInEmergencyPause = true
                emergencyPauseUntilMillis = pauseUntil

                backdrop.visibility = View.GONE
                hideKeyboard(reasonInput)
                onEmergencyPauseStarted(validation.normalizedReason, selectedMinutes, pauseUntil)
                syncAttachmentWithCallOrPause(now)
            }
        }

        actionsRow.addView(cancelBtn)
        actionsRow.addView(confirmBtn)

        card.addView(headerTitle)
        card.addView(headerBody)
        card.addView(reasonInput)
        card.addView(counterLabel)
        card.addView(durationLabel)
        card.addView(durationRow)
        card.addView(errorLabel)
        card.addView(actionsRow)

        dialogCenter.addView(card)
        dialogScroll.addView(dialogCenter)
        backdrop.addView(dialogScroll)
        return backdrop
    }

    private fun hideKeyboard(view: View) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    @Suppress("DEPRECATION")
    private fun createWindowLayoutParams(): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun roundedRect(
        fillColor: Int,
        radiusPx: Int,
        strokeColor: Int? = null,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx.toFloat()
        setColor(fillColor)
        if (strokeColor != null) {
            setStroke(dp(1), strokeColor)
        }
    }

    private fun resolvePalette(): OverlayPalette {
        val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = nightMode == Configuration.UI_MODE_NIGHT_YES
        return if (isDark) {
            OverlayPalette(
                background = Color.parseColor("#1A1511"),
                surfaceCard = Color.parseColor("#251E18"),
                dialogSurface = Color.parseColor("#2E251E"),
                border = Color.parseColor("#473A2F"),
                textPrimary = Color.parseColor("#F4EDE3"),
                textSecondary = Color.parseColor("#C7B8A6"),
                accent = Color.parseColor("#D4B08C"),
                accentOn = Color.parseColor("#231911"),
                badgeBackground = Color.parseColor("#352B22"),
                badgeText = Color.parseColor("#E8C9A8"),
                dangerBorder = Color.parseColor("#B85D43"),
                dangerText = Color.parseColor("#F09D84"),
            )
        } else {
            OverlayPalette(
                background = Color.parseColor("#FAF6F0"),
                surfaceCard = Color.parseColor("#F2EAE0"),
                dialogSurface = Color.parseColor("#FFFDF9"),
                border = Color.parseColor("#DED1C1"),
                textPrimary = Color.parseColor("#2B2118"),
                textSecondary = Color.parseColor("#6E5D4F"),
                accent = Color.parseColor("#7C5836"),
                accentOn = Color.parseColor("#FFFFFF"),
                badgeBackground = Color.parseColor("#EADCCB"),
                badgeText = Color.parseColor("#5B3F24"),
                dangerBorder = Color.parseColor("#A54A32"),
                dangerText = Color.parseColor("#9A3D26"),
            )
        }
    }

    private fun formatDuration(remainingMs: Long): String {
        val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()

    private data class OverlayPalette(
        val background: Int,
        val surfaceCard: Int,
        val dialogSurface: Int,
        val border: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val accent: Int,
        val accentOn: Int,
        val badgeBackground: Int,
        val badgeText: Int,
        val dangerBorder: Int,
        val dangerText: Int,
    )

    private class InterceptBackFrameLayout(context: Context) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }
}
