// SPDX-FileCopyrightText: Copyright 2026 Kuro Emulator Project
// SPDX-License-Identifier: GPL-3.0-or-later

package org.yuzu.yuzu_emu.fragments

import android.app.Dialog
import android.content.DialogInterface
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.ViewModelProvider
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.yuzu.yuzu_emu.R
import org.yuzu.yuzu_emu.model.TaskViewModel

class FirmwareProgressDialogFragment : DialogFragment() {
    private val taskViewModel: TaskViewModel by activityViewModels()

    private var completionHandled = false

    var onDialogComplete: (() -> Unit)? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = Dialog(requireContext(), android.R.style.Theme_Translucent_NoTitleBar)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setCancelable(false)
        if (!taskViewModel.isRunning.value) {
            taskViewModel.runTask()
        }
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = ComposeView(requireContext()).apply {
        setContent {
            FirmwareProgressContent(
                taskViewModel = taskViewModel,
                titleRes = requireArguments().getInt(TITLE, R.string.firmware_installing),
                onFinished = { result -> handleTaskComplete(result) }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            setDimAmount(0.78f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setGravity(Gravity.CENTER)
        }
    }

    private fun handleTaskComplete(result: Any) {
        if (completionHandled) {
            return
        }
        completionHandled = true
        val activity = activity ?: return
        dismiss()
        when (result) {
            is String -> Toast.makeText(activity, result, Toast.LENGTH_LONG).show()
            is MessageDialogFragment -> result.show(
                activity.supportFragmentManager,
                MessageDialogFragment.TAG
            )
        }
        taskViewModel.clear()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDialogComplete?.invoke()
    }

    companion object {
        const val TAG = "FirmwareProgressDialogFragment"

        private const val TITLE = "Title"

        fun newInstance(
            activity: FragmentActivity,
            titleId: Int,
            task: suspend (
                progressCallback: (max: Long, progress: Long) -> Boolean,
                messageCallback: (message: String) -> Unit
            ) -> Any
        ): FirmwareProgressDialogFragment {
            val dialog = FirmwareProgressDialogFragment()
            val args = Bundle()
            ViewModelProvider(activity)[TaskViewModel::class.java].task = task
            args.putInt(TITLE, titleId)
            dialog.arguments = args
            return dialog
        }
    }
}

private val RetroNavy = Color(0xFF0A1420)
private val RetroPanelBlue = Color(0xFF13263A)
private val RetroBorder = Color(0xFF2A5A80)
private val RetroCyan = Color(0xFF7FDBFF)
private val RetroGreen = Color(0xFF5CE69A)
private val RetroAmber = Color(0xFFFFCC66)
private val RetroRed = Color(0xFFE86A6A)
private val RetroTextDim = Color(0xFF9DB7CC)

private val LedColors = listOf(RetroAmber, RetroGreen, RetroCyan, RetroRed, RetroAmber)

@Composable
private fun FirmwareProgressContent(
    taskViewModel: TaskViewModel,
    titleRes: Int,
    onFinished: (Any) -> Unit
) {
    val progress by taskViewModel.progress.collectAsState()
    val maxProgress by taskViewModel.maxProgress.collectAsState()
    val message by taskViewModel.message.collectAsState()
    val isComplete by taskViewModel.isComplete.collectAsState()
    val result by taskViewModel.result.collectAsState()

    val percent = if (maxProgress > 0.0) {
        ((progress / maxProgress) * 100.0).roundToInt().coerceIn(0, 100)
    } else {
        0
    }

    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            elapsedSeconds = ((SystemClock.elapsedRealtime() - start) / 1000L).toInt()
            delay(250L)
        }
    }
    LaunchedEffect(isComplete) {
        if (isComplete) {
            onFinished(result)
        }
    }

    val elapsedText = String.format(
        Locale.US,
        "%02d:%02d",
        elapsedSeconds / 60,
        elapsedSeconds % 60
    )
    val stage = message.ifBlank {
        stringResource(R.string.kuro_firmware_progress_stage_unzip)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(RetroNavy)
                .border(1.dp, RetroBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(titleRes).uppercase(Locale.getDefault()),
                        color = RetroCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stage.uppercase(Locale.getDefault()),
                        color = RetroTextDim,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.size(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LedColors.forEachIndexed { index, color ->
                        RetroLed(index = index, color = color)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = percent.toString(),
                        style = TextStyle(
                            color = RetroAmber,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                    Text(
                        text = "%",
                        color = RetroAmber,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(start = 1.dp, bottom = 4.dp)
                    )
                }
                Text(
                    text = elapsedText,
                    color = RetroCyan,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(8.dp))

            SegmentedProgressBar(percent = percent)
        }
    }
}

@Composable
private fun SegmentedProgressBar(percent: Int) {
    val segments = 20
    val filled = ((percent / 100f) * segments).roundToInt().coerceIn(0, segments)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(RetroPanelBlue)
            .border(1.dp, RetroBorder, RoundedCornerShape(3.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(segments) { index ->
            val active = index < filled
            val segmentColor = when {
                !active -> Color(0xFF1B3144)
                index == filled - 1 -> RetroAmber
                else -> RetroGreen
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.dp))
                    .background(segmentColor)
            )
        }
    }
}

@Composable
private fun RetroLed(index: Int, color: Color) {
    val transition = rememberInfiniteTransition(label = "firmware led")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "firmware led phase"
    )
    val wave = ((sin(phase * 2.0 * PI + index * 0.85) + 1.0) / 2.0).toFloat()
    val alpha = 0.25f + 0.75f * wave
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(Color(0xFF050B12))
            .border(1.dp, RetroBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha * 0.3f))
        )
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha))
        )
    }
}
