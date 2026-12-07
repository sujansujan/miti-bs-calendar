package np.com.miti.patro.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import np.com.miti.patro.data.local.EventEntity
import np.com.miti.patro.domain.engine.BsCalendarData
import np.com.miti.patro.domain.engine.BsDateConverter
import np.com.miti.patro.domain.engine.TithiCalculator
import np.com.miti.patro.domain.model.BsDate
import np.com.miti.patro.domain.model.EventColor
import np.com.miti.patro.domain.model.EventRecurrence
import np.com.miti.patro.domain.model.MissingDayStrategy
import np.com.miti.patro.ui.components.AsciiHorizontalRule
import np.com.miti.patro.ui.components.BracketButton
import np.com.miti.patro.ui.components.MitiHaptic
import np.com.miti.patro.ui.components.PlaintextBox
import np.com.miti.patro.ui.components.PlaintextTextInput
import np.com.miti.patro.ui.components.PlaintextToggleRow
import np.com.miti.patro.ui.components.rememberMitiHaptics
import np.com.miti.patro.ui.theme.AppStrings
import np.com.miti.patro.ui.theme.LocalMitiPalette
import np.com.miti.patro.ui.theme.MitiMonospaceFont

@Composable
fun EventEditorDialog(
    anchorBsDate: BsDate,
    existingEvent: EventEntity?,
    defaultStrategy: MissingDayStrategy,
    defaultReminderHour: Int,
    defaultReminderMinute: Int,
    defaultReminderDaysBefore: Int,
    useDevanagari: Boolean,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit
) {
    val palette = LocalMitiPalette.current
    val haptics = rememberMitiHaptics()
    val ne = useDevanagari

    val effectiveBsDate = if (existingEvent != null) {
        BsDate(existingEvent.originBsYear, existingEvent.bsMonth, existingEvent.bsDay)
    } else {
        anchorBsDate
    }

    val anchorInfo = remember(effectiveBsDate) { TithiCalculator.calculateTithi(effectiveBsDate) }

    var title by remember { mutableStateOf(existingEvent?.title ?: "") }
    var notes by remember { mutableStateOf(existingEvent?.notes ?: "") }
    var recurrence by remember {
        mutableStateOf(existingEvent?.effectiveRecurrence ?: EventRecurrence.YEARLY_BS)
    }
    var monthlyBsDay by remember {
        mutableIntStateOf((existingEvent?.bsDay ?: anchorBsDate.day).coerceIn(1, 32))
    }
    var targetTithi by remember {
        mutableIntStateOf(
            if (existingEvent != null && existingEvent.shraddhaTithi in 1..30) {
                existingEvent.shraddhaTithi
            } else {
                anchorInfo.number
            }
        )
    }
    var shraddhaPurnimantaMonth by remember {
        mutableIntStateOf(
            if (existingEvent != null &&
                existingEvent.effectiveRecurrence == EventRecurrence.YEARLY_SHRADDHA &&
                existingEvent.shraddhaTithi in 1..30
            ) {
                TithiCalculator.amantaToPurnimantaMonth(
                    BsDateConverter.getShraddhaLunarMonth(existingEvent),
                    existingEvent.shraddhaTithi
                )
            } else {
                TithiCalculator.amantaToPurnimantaMonth(
                    anchorInfo.shuddhaLunarMonth,
                    anchorInfo.number
                )
            }
        )
    }
    var selectedColor by remember {
        mutableStateOf(existingEvent?.resolvedColor ?: EventColor.GREEN)
    }
    var isPersonalHoliday by remember {
        mutableStateOf(existingEvent?.isPersonalHoliday ?: false)
    }
    var reminderEnabled by remember {
        mutableStateOf(existingEvent?.reminderEnabled ?: true)
    }
    var reminderDaysBefore by remember {
        mutableIntStateOf(existingEvent?.reminderDaysBefore ?: defaultReminderDaysBefore)
    }
    var reminderHour by remember {
        mutableIntStateOf(existingEvent?.reminderHour ?: defaultReminderHour)
    }
    var reminderMinute by remember {
        mutableIntStateOf(existingEvent?.reminderMinute ?: defaultReminderMinute)
    }

    Dialog(onDismissRequest = onDismiss) {
        PlaintextBox(
            header = if (existingEvent == null) {
                AppStrings.newEventHeader(ne)
            } else {
                AppStrings.editEventHeader(ne)
            }
        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    val isTithiMode = recurrence.isTithiBased
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.eventModeLabel(ne),
                            color = palette.comment,
                            fontFamily = MitiMonospaceFont,
                            fontSize = 11.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            BracketButton(
                                label = AppStrings.modeSolarBs(ne),
                                highlighted = !isTithiMode,
                                onClick = {
                                    if (isTithiMode) recurrence = EventRecurrence.YEARLY_BS
                                },
                                textColor = if (!isTithiMode) palette.cyan else palette.comment,
                                compact = true
                            )
                            BracketButton(
                                label = AppStrings.modeShraddhaTithi(ne),
                                highlighted = isTithiMode,
                                onClick = {
                                    if (!isTithiMode) recurrence = EventRecurrence.YEARLY_SHRADDHA
                                },
                                textColor = if (isTithiMode) palette.orange else palette.comment,
                                compact = true
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.repeatScheduleLabel(ne),
                            color = palette.comment,
                            fontFamily = MitiMonospaceFont,
                            fontSize = 11.sp
                        )
                        if (!isTithiMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                BracketButton(
                                    label = AppStrings.repeatAnnualBtn(ne),
                                    highlighted = recurrence == EventRecurrence.YEARLY_BS,
                                    onClick = { recurrence = EventRecurrence.YEARLY_BS },
                                    textColor = if (recurrence == EventRecurrence.YEARLY_BS) palette.green else palette.comment,
                                    compact = true
                                )
                                BracketButton(
                                    label = AppStrings.repeatMonthlyBtn(ne),
                                    highlighted = recurrence == EventRecurrence.MONTHLY_BS,
                                    onClick = { recurrence = EventRecurrence.MONTHLY_BS },
                                    textColor = if (recurrence == EventRecurrence.MONTHLY_BS) palette.cyan else palette.comment,
                                    compact = true
                                )
                                BracketButton(
                                    label = AppStrings.repeatOnceBtn(ne),
                                    highlighted = recurrence == EventRecurrence.ONE_TIME,
                                    onClick = { recurrence = EventRecurrence.ONE_TIME },
                                    textColor = if (recurrence == EventRecurrence.ONE_TIME) palette.yellow else palette.comment,
                                    compact = true
                                )
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                BracketButton(
                                    label = AppStrings.tithiAnnualShraddhaBtn(ne),
                                    highlighted = recurrence == EventRecurrence.YEARLY_SHRADDHA,
                                    onClick = { recurrence = EventRecurrence.YEARLY_SHRADDHA },
                                    textColor = if (recurrence == EventRecurrence.YEARLY_SHRADDHA) palette.orange else palette.comment,
                                    compact = true
                                )
                                BracketButton(
                                    label = AppStrings.tithiMonthlyBtn(ne),
                                    highlighted = recurrence == EventRecurrence.MONTHLY_TITHI,
                                    onClick = { recurrence = EventRecurrence.MONTHLY_TITHI },
                                    textColor = if (recurrence == EventRecurrence.MONTHLY_TITHI) palette.cyan else palette.comment,
                                    compact = true
                                )
                                BracketButton(
                                    label = AppStrings.tithiBiweeklyBtn(ne),
                                    highlighted = recurrence == EventRecurrence.BIWEEKLY_TITHI,
                                    onClick = {
                                        recurrence = EventRecurrence.BIWEEKLY_TITHI
                                        targetTithi = ((targetTithi - 1).mod(15)) + 1
                                    },
                                    textColor = if (recurrence == EventRecurrence.BIWEEKLY_TITHI) palette.green else palette.comment,
                                    compact = true
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    when (recurrence) {
                        EventRecurrence.YEARLY_BS, EventRecurrence.ONE_TIME -> {
                            Text(
                                text = "${AppStrings.bsDateFieldLabel(ne)} ${effectiveBsDate.formatHuman(ne)}",
                                color = palette.orange,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        EventRecurrence.MONTHLY_BS -> {
                            val dayStr = BsCalendarData.formatNumber(monthlyBsDay, ne)
                            Text(
                                text = "${AppStrings.everyBsMonthDayLabel(ne)} $dayStr",
                                color = palette.orange,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BracketButton(
                                    label = "-1d",
                                    onClick = { monthlyBsDay = if (monthlyBsDay <= 1) 32 else monthlyBsDay - 1 },
                                    compact = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(1, 15, 30).forEach { presetDay ->
                                        BracketButton(
                                            label = BsCalendarData.formatNumber(presetDay, ne),
                                            highlighted = (monthlyBsDay == presetDay),
                                            onClick = { monthlyBsDay = presetDay },
                                            textColor = if (monthlyBsDay == presetDay) palette.cyan else palette.comment,
                                            compact = true
                                        )
                                    }
                                }
                                BracketButton(
                                    label = "+1d",
                                    onClick = { monthlyBsDay = if (monthlyBsDay >= 32) 1 else monthlyBsDay + 1 },
                                    compact = true
                                )
                            }
                        }

                        EventRecurrence.YEARLY_SHRADDHA -> {
                            val mName = BsCalendarData.monthName(shraddhaPurnimantaMonth, ne)
                            val tInfo = TithiCalculator.buildTithiInfo(targetTithi)
                            val tDisplay = if (ne) {
                                "${tInfo.nepaliName} (${tInfo.paksha.nepaliName})"
                            } else {
                                "${tInfo.englishName} (${tInfo.paksha.shortCode})"
                            }
                            Text(
                                text = "${AppStrings.shraddhaTithiFieldLabel(ne)} $mName • $tDisplay",
                                color = palette.orange,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BracketButton(
                                    label = "-Month",
                                    onClick = {
                                        shraddhaPurnimantaMonth = if (shraddhaPurnimantaMonth <= 1) 12 else shraddhaPurnimantaMonth - 1
                                    }
                                )
                                Text(
                                    text = mName,
                                    color = palette.cyan,
                                    fontFamily = MitiMonospaceFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                BracketButton(
                                    label = "+Month",
                                    onClick = {
                                        shraddhaPurnimantaMonth = if (shraddhaPurnimantaMonth >= 12) 1 else shraddhaPurnimantaMonth + 1
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BracketButton(
                                    label = "-Tithi",
                                    onClick = {
                                        targetTithi = if (targetTithi <= 1) 30 else targetTithi - 1
                                    }
                                )
                                Text(
                                    text = "${tInfo.phaseSymbol} #${BsCalendarData.formatNumber(targetTithi, ne)}",
                                    color = palette.cyan,
                                    fontFamily = MitiMonospaceFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                BracketButton(
                                    label = "+Tithi",
                                    onClick = {
                                        targetTithi = if (targetTithi >= 30) 1 else targetTithi + 1
                                    }
                                )
                            }
                        }

                        EventRecurrence.MONTHLY_TITHI -> {
                            val tInfo = TithiCalculator.buildTithiInfo(targetTithi)
                            val tDisplay = if (ne) {
                                "${tInfo.nepaliName} (${tInfo.paksha.nepaliName})"
                            } else {
                                "${tInfo.englishName} (${tInfo.paksha.shortCode})"
                            }
                            Text(
                                text = "${AppStrings.monthlyTithiFieldLabel(ne)} $tDisplay",
                                color = palette.orange,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BracketButton(
                                    label = "-Tithi",
                                    onClick = { targetTithi = if (targetTithi <= 1) 30 else targetTithi - 1 },
                                    compact = true
                                )
                                Text(
                                    text = "${tInfo.phaseSymbol} #${BsCalendarData.formatNumber(targetTithi, ne)}",
                                    color = palette.cyan,
                                    fontFamily = MitiMonospaceFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                BracketButton(
                                    label = "+Tithi",
                                    onClick = { targetTithi = if (targetTithi >= 30) 1 else targetTithi + 1 },
                                    compact = true
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    15 to (if (ne) "पूर्णिमा" else "Purnima"),
                                    30 to (if (ne) "औंसी" else "Aunsi"),
                                    11 to (if (ne) "शु.एका" else "S-Ekad"),
                                    19 to (if (ne) "कृ.चतु" else "K-Chat")
                                ).forEach { (presetNum, presetLbl) ->
                                    BracketButton(
                                        label = presetLbl,
                                        highlighted = (targetTithi == presetNum),
                                        onClick = { targetTithi = presetNum },
                                        textColor = if (targetTithi == presetNum) palette.cyan else palette.comment,
                                        compact = true
                                    )
                                }
                            }
                        }

                        EventRecurrence.BIWEEKLY_TITHI -> {
                            val pakshaDay = ((targetTithi - 1).mod(15)) + 1
                            val tInfo = TithiCalculator.buildTithiInfo(pakshaDay)
                            val tName = if (ne) {
                                if (pakshaDay == 15) "पूर्णिमा / औंसी" else tInfo.nepaliName
                            } else {
                                if (pakshaDay == 15) "Purnima / Aunsi" else tInfo.englishName
                            }
                            Text(
                                text = "${AppStrings.biweeklyTithiFieldLabel(ne)} $tName",
                                color = palette.orange,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BracketButton(
                                    label = "-Tithi",
                                    onClick = { targetTithi = if (pakshaDay <= 1) 15 else pakshaDay - 1 },
                                    compact = true
                                )
                                Text(
                                    text = "#${BsCalendarData.formatNumber(pakshaDay, ne)} (S+K)",
                                    color = palette.cyan,
                                    fontFamily = MitiMonospaceFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                BracketButton(
                                    label = "+Tithi",
                                    onClick = { targetTithi = if (pakshaDay >= 15) 1 else pakshaDay + 1 },
                                    compact = true
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    11 to (if (ne) "एकादशी" else "Ekadashi"),
                                    8 to (if (ne) "अष्टमी" else "Ashtami"),
                                    4 to (if (ne) "चतुर्थी" else "Chaturthi"),
                                    13 to (if (ne) "प्रदोष" else "Pradosh")
                                ).forEach { (presetNum, presetLbl) ->
                                    BracketButton(
                                        label = presetLbl,
                                        highlighted = (pakshaDay == presetNum),
                                        onClick = { targetTithi = presetNum },
                                        textColor = if (pakshaDay == presetNum) palette.green else palette.comment,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = AppStrings.titleFieldLabel(ne),
                        color = palette.foreground,
                        fontFamily = MitiMonospaceFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PlaintextTextInput(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        placeholder = AppStrings.titlePlaceholder(ne)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = AppStrings.notesFieldLabel(ne),
                        color = palette.foreground,
                        fontFamily = MitiMonospaceFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PlaintextTextInput(
                        value = notes,
                        onValueChange = { notes = it.take(500) },
                        placeholder = AppStrings.notesPlaceholder(ne),
                        singleLine = false
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = AppStrings.colorLabel(ne),
                        color = palette.foreground,
                        fontFamily = MitiMonospaceFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EventColor.entries.forEach { swatch ->
                            val c = swatch.composeColor(palette)
                            val isSelectedSwatch = (swatch == selectedColor)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .background(c)
                                    .border(
                                        width = if (isSelectedSwatch) 2.dp else 1.dp,
                                        color = if (isSelectedSwatch) palette.foreground else palette.comment
                                    )
                                    .clickable {
                                        haptics(MitiHaptic.TICK)
                                        selectedColor = swatch
                                        if (swatch == EventColor.RED) {
                                            isPersonalHoliday = true
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelectedSwatch) {
                                    Text(
                                        text = "*",
                                        color = palette.background,
                                        fontFamily = MitiMonospaceFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    AsciiHorizontalRule()
                    Spacer(modifier = Modifier.height(4.dp))

                    PlaintextToggleRow(
                        label = AppStrings.personalHolidayCheckbox(ne),
                        checked = isPersonalHoliday,
                        onToggle = {
                            isPersonalHoliday = !isPersonalHoliday
                            if (isPersonalHoliday && selectedColor == EventColor.GREEN) {
                                selectedColor = EventColor.RED
                            }
                        },
                        activeColor = palette.red,
                        labelColor = if (isPersonalHoliday) palette.red else palette.foreground
                    )

                    PlaintextToggleRow(
                        label = AppStrings.reminderCheckbox(ne),
                        checked = reminderEnabled,
                        onToggle = { reminderEnabled = !reminderEnabled },
                        activeColor = palette.green,
                        labelColor = if (reminderEnabled) palette.foreground else palette.comment
                    )

                    if (reminderEnabled) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(0, 1, 3, 7).forEach { d ->
                                val label = if (d == 0) {
                                    AppStrings.todayTag(ne)
                                } else {
                                    "-${BsCalendarData.formatNumber(d, ne)}d"
                                }
                                BracketButton(
                                    label = label,
                                    highlighted = (reminderDaysBefore == d),
                                    onClick = { reminderDaysBefore = d }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${AppStrings.timeLabel(ne)} ${BsCalendarData.formatTime24h(reminderHour, reminderMinute, ne)}",
                                color = palette.cyan,
                                fontFamily = MitiMonospaceFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BracketButton(
                                    label = "-1h",
                                    onClick = { reminderHour = (reminderHour + 23) % 24 }
                                )
                                BracketButton(
                                    label = "+1h",
                                    onClick = { reminderHour = (reminderHour + 1) % 24 }
                                )
                                BracketButton(
                                    label = "+15m",
                                    onClick = { reminderMinute = (reminderMinute + 15) % 60 }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                AsciiHorizontalRule()
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BracketButton(
                        label = AppStrings.cancelBtn(ne),
                        onClick = onDismiss,
                        textColor = palette.red
                    )
                    BracketButton(
                        label = AppStrings.saveBtn(ne),
                        enabled = title.isNotBlank(),
                        highlighted = title.isNotBlank(),
                        haptic = MitiHaptic.CONFIRM,
                        onClick = {
                            val cleanTitle = title.trim().take(100)
                            if (cleanTitle.isNotEmpty()) {
                                val savedDate = when (recurrence) {
                                    EventRecurrence.YEARLY_SHRADDHA -> {
                                        val targetAmanta = TithiCalculator.purnimantaToAmantaMonth(
                                            shraddhaPurnimantaMonth,
                                            targetTithi
                                        )
                                        if (existingEvent != null &&
                                            existingEvent.effectiveRecurrence == EventRecurrence.YEARLY_SHRADDHA &&
                                            targetAmanta == BsDateConverter.getShraddhaLunarMonth(existingEvent) &&
                                            targetTithi == existingEvent.shraddhaTithi
                                        ) {
                                            effectiveBsDate
                                        } else {
                                            BsDateConverter.findAnchorDateForShraddha(
                                                targetAmantaMonth = targetAmanta,
                                                targetTithi = targetTithi,
                                                preferredBsYear = effectiveBsDate.year
                                            )
                                        }
                                    }

                                    EventRecurrence.MONTHLY_BS -> {
                                        BsDate(effectiveBsDate.year, effectiveBsDate.month, monthlyBsDay)
                                    }

                                    else -> effectiveBsDate
                                }
                                val savedTithi = when (recurrence) {
                                    EventRecurrence.YEARLY_SHRADDHA,
                                    EventRecurrence.MONTHLY_TITHI -> targetTithi.coerceIn(1, 30)
                                    EventRecurrence.BIWEEKLY_TITHI -> ((targetTithi - 1).mod(15)) + 1
                                    else -> 0
                                }
                                val entity = EventEntity(
                                    id = existingEvent?.id ?: 0L,
                                    title = cleanTitle,
                                    note = notes.trim().take(500),
                                    bsMonth = savedDate.month,
                                    bsDay = savedDate.day,
                                    startBsYear = savedDate.year,
                                    isPersonalHoliday = isPersonalHoliday,
                                    colorKey = selectedColor.key,
                                    isShraddha = (recurrence == EventRecurrence.YEARLY_SHRADDHA),
                                    shraddhaTithi = savedTithi,
                                    isRepeating = recurrence.isRepeating,
                                    recurrence = recurrence.key,
                                    reminderEnabled = reminderEnabled,
                                    reminderDaysBefore = reminderDaysBefore,
                                    reminderHour = reminderHour,
                                    reminderMinute = reminderMinute
                                )
                                onSave(entity)
                            }
                        },
                        textColor = palette.green
                    )
                }
            }
        }
    }
