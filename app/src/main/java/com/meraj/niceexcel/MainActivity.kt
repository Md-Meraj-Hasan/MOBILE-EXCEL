package com.meraj.niceexcel

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {
    private var rowCount = 50
    // Start with A:Z and expand the worksheet viewport only when required.
    private var colLimit = 26
    private val maxSupportedColumns = 512
    private val sheets = linkedMapOf<String, MutableMap<String,String>>()
    private val styles = linkedMapOf<String, MutableMap<String, CellStyle>>()
    // OOXML merged ranges, keyed by worksheet name (e.g. A1:B3).
    private val mergedRangesBySheet = linkedMapOf<String, MutableList<String>>()
    private var reportingMetadata: String? = null
    private var filterColumn: String? = null
    private var filterText: String? = null
    private val filterCriteria = linkedMapOf<String, String>()
    private var filterAllColumns = false
    private var tableHeaderRow: Int? = null
    private var sheetName = "Sheet1"
    private var selected = "A1"
    private var activeTopSection = "Home"
    private var dayPaletteIndex = 0
    private var darkMode = false
    private data class DayPalette(
        val name: String, val primary: Int, val pale: Int, val ink: Int,
        val soft: Int, val border: Int, val light: Int, val accent: Int, val gridLine: Int, val highlight: Int
    )
    private val dayPalettes = listOf(
DayPalette("Green", Color.rgb(17,94,57), Color.rgb(209,250,229), Color.rgb(6,78,59), Color.rgb(227,244,234), Color.rgb(204,218,209), Color.rgb(213,229,218), Color.rgb(21,93,66), Color.rgb(220,228,222), Color.rgb(209,250,229)),
DayPalette("Ocean Blue", Color.rgb(30,86,150), Color.rgb(219,234,254), Color.rgb(30,64,115), Color.rgb(230,240,255), Color.rgb(190,210,238), Color.rgb(214,228,247), Color.rgb(37,99,235), Color.rgb(214,224,239), Color.rgb(219,234,254)),
DayPalette("Royal Purple", Color.rgb(105,55,150), Color.rgb(237,224,255), Color.rgb(76,29,120), Color.rgb(245,237,255), Color.rgb(215,196,238), Color.rgb(230,215,246), Color.rgb(126,58,180), Color.rgb(226,216,237), Color.rgb(237,224,255)),
DayPalette("Teal", Color.rgb(0,105,105), Color.rgb(204,251,241), Color.rgb(17,78,78), Color.rgb(224,247,244), Color.rgb(180,222,216), Color.rgb(205,232,228), Color.rgb(13,148,136), Color.rgb(211,229,225), Color.rgb(204,251,241)),
DayPalette("Sunset Orange", Color.rgb(180,83,9), Color.rgb(255,237,213), Color.rgb(124,45,18), Color.rgb(255,244,230), Color.rgb(240,205,174), Color.rgb(247,224,202), Color.rgb(234,120,35), Color.rgb(239,222,205), Color.rgb(255,237,213)),
DayPalette("Ruby Red", Color.rgb(159,35,55), Color.rgb(255,228,230), Color.rgb(136,19,35), Color.rgb(255,239,240), Color.rgb(239,190,196), Color.rgb(247,215,219), Color.rgb(190,45,65), Color.rgb(239,216,219), Color.rgb(255,228,230)),
DayPalette("Rose Pink", Color.rgb(157,45,105), Color.rgb(252,231,243), Color.rgb(131,24,85), Color.rgb(253,242,248), Color.rgb(235,195,218), Color.rgb(246,218,235), Color.rgb(219,39,119), Color.rgb(239,220,232), Color.rgb(252,231,243)),
DayPalette("Indigo", Color.rgb(67,56,150), Color.rgb(224,231,255), Color.rgb(49,46,129), Color.rgb(238,240,255), Color.rgb(194,199,239), Color.rgb(216,220,248), Color.rgb(79,70,229), Color.rgb(219,221,241), Color.rgb(224,231,255)),
DayPalette("Earth Brown", Color.rgb(120,72,38), Color.rgb(245,230,211), Color.rgb(92,51,23), Color.rgb(250,242,232), Color.rgb(225,204,180), Color.rgb(238,222,202), Color.rgb(161,98,50), Color.rgb(235,224,210), Color.rgb(245,230,211)),
DayPalette("Slate Gray", Color.rgb(71,85,105), Color.rgb(226,232,240), Color.rgb(51,65,85), Color.rgb(241,245,249), Color.rgb(203,213,225), Color.rgb(222,229,238), Color.rgb(100,116,139), Color.rgb(222,228,235), Color.rgb(226,232,240)),
DayPalette("Black", Color.rgb(24,28,36), Color.rgb(238,238,238), Color.rgb(20,20,20), Color.rgb(250,250,250), Color.rgb(205,205,205), Color.rgb(225,225,225), Color.rgb(65,78,98), Color.rgb(65,78,98), Color.rgb(220,220,220)),
    )
    private fun themedColor(color: Int): Int {
        val p = dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)]
        if (darkMode) return when (color) {
            Color.rgb(17,94,57), Color.rgb(21,93,66) -> p.primary
            Color.rgb(209,250,229), Color.rgb(207,239,220) -> Color.rgb(35,48,68)
            Color.rgb(6,78,59), Color.rgb(34,75,54), Color.rgb(35,70,50), Color.rgb(45,65,54) -> Color.rgb(232,240,250)
            Color.rgb(227,244,234), Color.rgb(236,246,239), Color.rgb(232,240,235), Color.rgb(225,242,232), Color.rgb(231,237,233) -> Color.rgb(20,29,44)
            Color.rgb(204,218,209), Color.rgb(198,207,214) -> Color.rgb(43,57,77)
            Color.rgb(213,229,218), Color.rgb(224,232,239) -> Color.rgb(31,44,64)
            Color.rgb(174,187,198) -> Color.rgb(65,82,106)
            Color.rgb(24,32,39) -> Color.rgb(235,241,250)
            Color.rgb(55,67,77) -> Color.rgb(190,204,224)
            else -> color
        }
        return when (color) {
            Color.rgb(17,94,57), Color.rgb(21,93,66) -> p.primary
            Color.rgb(209,250,229), Color.rgb(207,239,220) -> p.pale
            Color.rgb(6,78,59), Color.rgb(34,75,54), Color.rgb(35,70,50), Color.rgb(45,65,54) -> p.ink
            Color.rgb(227,244,234), Color.rgb(236,246,239), Color.rgb(232,240,235), Color.rgb(225,242,232), Color.rgb(231,237,233) -> p.soft
            Color.rgb(204,218,209), Color.rgb(198,207,214) -> p.border
            Color.rgb(213,229,218), Color.rgb(224,232,239) -> p.light
            Color.rgb(174,187,198) -> p.gridLine
            else -> color
        }
    }
    private fun themedSurface(color: Int): Int {
        if (!darkMode) return themedColor(color)
        return when (color) {
            Color.WHITE -> Color.BLACK
            Color.rgb(245,247,249) -> Color.rgb(11,16,32)
            Color.rgb(232,240,235), Color.rgb(227,244,234), Color.rgb(236,246,239) -> Color.rgb(18,26,43)
            Color.rgb(225,242,232), Color.rgb(224,232,239), Color.rgb(213,229,218), Color.rgb(231,237,233) -> Color.rgb(25,37,56)
            else -> themedColor(color)
        }
    }

    private fun themedCellTextColor(color: Int): Int {
        if (!darkMode) return themedColor(color)
        // Existing workbooks may store explicit dark font colours. On a black
        // sheet those colours become invisible, so lift only low-luminance text.
        val luminance = (Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000
        return if (luminance < 145) Color.rgb(235,241,250) else color
    }

    private fun contrastAwareCellTextColor(foreground: Int, background: Int): Int {
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        fun luminance(color: Int): Double =
            0.2126 * channel(Color.red(color)) +
            0.7152 * channel(Color.green(color)) +
            0.0722 * channel(Color.blue(color))
        val fg = luminance(foreground)
        val bg = luminance(background)
        fun contrastRatio(a: Double, b: Double): Double =
            (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        if (contrastRatio(fg, bg) >= 4.5) return foreground
        val blackRatio = contrastRatio(0.0, bg)
        val whiteRatio = contrastRatio(1.0, bg)
        return if (blackRatio >= whiteRatio) Color.BLACK else Color.WHITE
    }

    /** Preserve the exact user-selected font colour. */
    private fun readableCellTextColor(address: String?, style: CellStyle?): Int =
        if (style != null) style.textColor else themedCellTextColor(Color.rgb(24, 32, 39))

    private fun updateSystemBars() {
        // Keep both Android system bars visually connected to the active app theme.
        // The day palette uses a dark primary colour, so white system icons remain
        // readable; Black Theme uses black bars with the same light-icon treatment.
        val systemBarColor = if (darkMode) Color.BLACK
            else dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].primary

        // On Android 11+ draw the system-bar colour behind transparent bars;
        // the screen container paints the same colour into the protected inset areas.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        } else {
            window.statusBarColor = systemBarColor
            window.navigationBarColor = systemBarColor
        }

        // The bars are dark, so retain white status/navigation icons.
        window.decorView.systemUiVisibility = 0

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
    }

    private fun toggleDarkTheme() {
        darkMode = !darkMode
        getSharedPreferences("niceexcel_theme", MODE_PRIVATE).edit()
            .putBoolean("dark_mode", darkMode)
            .putInt("day_palette_index", dayPaletteIndex)
            .putInt("day_palette_primary", dayPalettes[dayPaletteIndex].primary)
            .apply()
        updateSystemBars()
        val currentSheet = sheetName
        val currentCell = selected
        buildUi()
        sheetName = currentSheet
        selected = currentCell
        render()
        showTopMenu(activeTopSection)
        status.text = if (darkMode) "Black theme applied" else "Day theme applied"
    }

    private fun chooseDayPalette() {
        val names = dayPalettes.map { it.name }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Choose Day Mode Colour")
            .setSingleChoiceItems(names, dayPaletteIndex) { dialog, which ->
                dayPaletteIndex = which
                darkMode = dayPalettes[which].name.equals("Black", ignoreCase = true)
                getPreferences(MODE_PRIVATE).edit().putInt("day_palette_index", which).apply()
                getSharedPreferences("niceexcel_theme", MODE_PRIVATE).edit()
                    .putInt("day_palette_index", which)
                    .putInt("day_palette_primary", dayPalettes[which].primary)
                    .putBoolean("dark_mode", darkMode)
                    .apply()
                updateSystemBars()
                dialog.dismiss()
                val currentSheet = sheetName
                val currentCell = selected
                buildUi()
                sheetName = currentSheet
                selected = currentCell
                render()
                showTopMenu(activeTopSection)
                status.text = "${dayPalettes[which].name} day colour applied"
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private var ribbonToolsVisible = false
    private val undoHistory = mutableMapOf<String, MutableList<Map<String, String>>>()
    private val redoHistory = mutableMapOf<String, MutableList<Map<String, String>>>()
    private lateinit var grid: LinearLayout
    private lateinit var drawingOverlay: android.view.View
    private val nativeShapes = mutableMapOf<String, MutableList<NativeShape>>()
    // Symbols are display-only cell decorations. They are never written to worksheet values.
    private data class CellSymbol(val value: String, val atEnd: Boolean)
    private val cellSymbols = mutableMapOf<String, MutableMap<String, CellSymbol>>()
    private val symbolUndoHistory = mutableMapOf<String, MutableList<Map<String, CellSymbol>>>()
    private val symbolRedoHistory = mutableMapOf<String, MutableList<Map<String, CellSymbol>>>()
    private var selectedNativeShape: NativeShape? = null
    private var draggingNativeShape: NativeShape? = null
    private var resizingNativeShape = false
    private var lastShapeTouchX = 0f
    private var lastShapeTouchY = 0f
    private data class NativeShape(val id: String, val kind: String, val bounds: android.graphics.RectF, var fill: Int, var stroke: Int, var strokeWidth: Float = 2f, var text: String = "Text", var anchorCell: String? = null)
    private lateinit var verticalScroll: ScrollView
    private lateinit var headerHorizontal: HorizontalScrollView
    private lateinit var frozenRowHorizontal: HorizontalScrollView
    private lateinit var bodyHorizontal: HorizontalScrollView
    private lateinit var columnHeader: LinearLayout
    private lateinit var frozenFirstRow: LinearLayout
    private lateinit var cellName: TextView
    private lateinit var formula: EditText
    private lateinit var status: TextView
    private lateinit var sheetTabs: LinearLayout
    private lateinit var ribbonTools: LinearLayout
    private var pendingCsv = ""
    private var selectedCellView: TextView? = null
    private val cellViews = mutableMapOf<String, TextView>()
    // Cache each cell view's rendered background signature. Sheet switching often reuses
    // the same 1,300 TextViews; do not allocate a new GradientDrawable when its appearance
    // (fill, border, selection state) has not actually changed.
    private val appliedCellBackgrounds = java.util.WeakHashMap<TextView, String>()
    private val mergedOriginalTextSizes = java.util.WeakHashMap<TextView, Float>()
    // Formula results are expensive (POI + fallback evaluator); reuse them across style-only renders.
    private val formulaDisplayCache = mutableMapOf<String, String>()
    // Array-formula result cells are cached separately; the workbook stores only the anchor formula.
    private val formulaSpillCache = mutableMapOf<String, String>()
    // CPU-heavy data operations run off the UI thread; Android views are updated only on main.
    // Bounded four-worker pool: independent CPU tasks may run in parallel without
    // allowing an unlimited backlog. Never use CallerRunsPolicy because it could
    // accidentally execute expensive work on Android's UI thread.
    private val backgroundExecutor = ThreadPoolExecutor(
        4, 4,
        30L, TimeUnit.SECONDS,
        ArrayBlockingQueue<Runnable>(64),
        { runnable ->
            Thread(runnable, "NiceExcel-Worker").apply { isDaemon = true }
        },
        ThreadPoolExecutor.AbortPolicy()
    )
    private val mainHandler = Handler(Looper.getMainLooper())
    private val filterJobId = AtomicInteger(0)
    private val sortJobId = AtomicInteger(0)
    private val formulaRecalcJobId = AtomicInteger(0)
    // Incremented whenever the UI rebuilds after a workbook mutation; workers must
    // validate this token before committing snapshots computed from older state.
    private val workbookRevision = AtomicInteger(0)
    // Cached pixel-independent column widths from the last full layout.
    private var lastColumnWidths: List<Int> = List(26) { 39 }
    // Widths are cached per sheet so switching sheets does not rescan every workbook cell.
    private val columnWidthsBySheet = mutableMapOf<String, List<Int>>()
    // Build row line counts in one pass and reuse them during grid layout. Null means invalidated.
    private var cachedExplicitLineCountsByRow: Map<Int, Int>? = null
    // Cancels stale frame-batched grid builds when the user switches sheets or rerenders.
    private var renderGeneration = 0
    private val cellAddressRowPattern = Regex("^[A-Z]+(\\d+)$")
    private var lastTapAddress: String? = null
    private var lastTapAt = 0L
    private var editingAddress: String? = null
    // If a user taps another cell while an inline editor is still losing focus,
    // queue that target and start editing it after the previous editor commits.
    private var pendingEditAddress: String? = null
    private var keepEditingOnNextCellTap = false
    // Commits an active inline edit when the IME is dismissed or Android Back is pressed.
    private var activeInlineCommit: (() -> Unit)? = null
    private var activeInlineCommitForCellChange: (() -> Unit)? = null
    // Monotonic edit-session token prevents delayed IME/focus callbacks from committing
    // a newer cell after the user has already moved on.
    private var inlineEditGeneration = 0L
    private var keyboardWasVisible = false
    private var backInvokedCallback: OnBackInvokedCallback? = null
    private var selectedRangeCells: List<String> = emptyList()
    private var selectedRangeLabel: String? = null
    // Rows in this set wrap text into at most two lines; other rows stay single-line.
    private val wrappedRowsBySheet = mutableMapOf<String, MutableSet<Int>>()
    private val wrappedRows get() = wrappedRowsBySheet.getOrPut(sheetName) { mutableSetOf() }

    private val data get() = sheets.getOrPut(sheetName) { mutableMapOf() }
    private val sheetStyles get() = styles.getOrPut(sheetName) { mutableMapOf() }
    private fun styleFor(address: String) = sheetStyles.getOrPut(address) { CellStyle() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themePrefs = getSharedPreferences("niceexcel_theme", MODE_PRIVATE)
        dayPaletteIndex = themePrefs.getInt("day_palette_index", getPreferences(MODE_PRIVATE).getInt("day_palette_index", 2)).coerceIn(dayPalettes.indices)
        darkMode = themePrefs.getBoolean("dark_mode", false)
        // Android 15 enforces edge-to-edge for targetSdk 35. Handle system and
        // keyboard insets explicitly so the worksheet UI stays in the usable area.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        }
        updateSystemBars()
        themePrefs.edit().putInt("day_palette_primary", dayPalettes[dayPaletteIndex].primary).apply()
        if (!restoreLastWorkbook()) {
            sheets["Sheet1"] = mutableMapOf(
                "A1" to "Item", "B1" to "Qty", "C1" to "Price", "D1" to "Total",
                "A2" to "Notebook", "B2" to "3", "C2" to "12.5", "D2" to "=B2*C2",
                "A3" to "Pen", "B3" to "5", "C3" to "2", "D3" to "=B3*C3",
                "A4" to "Grand Total", "D4" to "=SUM(D2:D3)"
            )
            sheets["Sheet2"] = mutableMapOf()
            sheets["Sheet3"] = mutableMapOf()
            styles["Sheet1"] = mutableMapOf()
            styles["Sheet2"] = mutableMapOf()
            styles["Sheet3"] = mutableMapOf()
            val defaultWidths = List(colLimit) { c -> autoFitWidth(colName(c).length) }
            columnWidthsBySheet["Sheet1"] = defaultWidths
            columnWidthsBySheet["Sheet2"] = defaultWidths
            columnWidthsBySheet["Sheet3"] = defaultWidths
        }
        buildUi()
    }

    private fun lastWorkbookFile() = java.io.File(filesDir, "niceexcel_last_session.xlsx")

    /** Restore the last locally autosaved workbook before showing the demo workbook. */
    private fun restoreLastWorkbook(): Boolean {
        val file = lastWorkbookFile()
        if (!file.isFile || file.length() <= 0L) return false
        return try {
            val restored = file.inputStream().use { XlsxCodec.read(it) }
            if (restored.sheets.isEmpty()) return false
            sheets.clear(); sheets.putAll(restored.sheets)
            styles.clear(); styles.putAll(restored.styles)
            mergedRangesBySheet.clear()
            restored.mergedRanges.forEach { (name, ranges) -> mergedRangesBySheet[name] = ranges.toMutableList() }
            reportingMetadata = restored.reportingMetadata
            restoreNativeShapesFromMetadata()
            sheetName = getPreferences(MODE_PRIVATE).getString("last_session_sheet", null)
                ?.takeIf { restored.sheets.containsKey(it) } ?: restored.sheets.keys.first()
            selected = getPreferences(MODE_PRIVATE).getString("last_session_cell", "A1") ?: "A1"
            val lastRow = sheets.values.flatMap { it.keys }
                .mapNotNull { Regex("[A-Z]+([0-9]+)").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
                .maxOrNull() ?: 50
            val lastMergeRow = mergedRangesBySheet.values.flatten().flatMap { it.split(":") }
                .mapNotNull { Regex("[A-Z]+([0-9]+)").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
                .maxOrNull() ?: 50
            rowCount = max(50, max(lastRow, lastMergeRow))
            val restoredColumnCount = requiredColumnsForWorkbook(sheets, styles, mergedRangesBySheet)
            ensureColumnCapacity(restoredColumnCount)
            val widths = List(colLimit) { c -> autoFitWidth(colName(c).length) }
            sheets.keys.forEach { name -> columnWidthsBySheet[name] = widths }
            true
        } catch (error: Exception) {
            Log.e("NiceExcel", "Last workbook recovery failed", error)
            false
        }
    }

    // Recovery autosaves use a dedicated single-worker queue so XLSX compression and
    // fsync never block Android's UI/lifecycle thread. A one-item queue keeps only the
    // newest pending snapshot if edits trigger autosaves faster than storage can write.
    private val autosaveExecutor = ThreadPoolExecutor(
        1, 1,
        30L, TimeUnit.SECONDS,
        ArrayBlockingQueue<Runnable>(1),
        { runnable -> Thread(runnable, "NiceExcel-Autosave").apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy()
    ).apply { allowCoreThreadTimeOut(true) }

    /** Capture workbook state on the UI thread, then serialize and sync it in the background. */
    private fun persistLastWorkbook() {
        if (sheets.isEmpty()) return
        try {
            // Commit an active editor before taking the immutable workbook snapshot.
            activeInlineCommit?.invoke()
            val snapshotSheets = sheets.mapValues { it.value.toMap() }
            val snapshotStyles = styles.mapValues { (_, values) -> values.mapValues { it.value.copy() } }
            val snapshotMerges = mergedRangesBySheet.mapValues { it.value.toList() }
            val snapshotMetadata = metadataForSave()
            val snapshotSheetName = sheetName
            val snapshotCell = selected

            getPreferences(MODE_PRIVATE).edit()
                .putString("last_session_sheet", snapshotSheetName)
                .putString("last_session_cell", snapshotCell)
                .apply()

            val saveTask = Runnable {
                val temp = java.io.File(filesDir, "niceexcel_last_session.tmp")
                try {
                    java.io.FileOutputStream(temp).use { output ->
                        XlsxCodec.write(output, snapshotSheets, snapshotStyles, snapshotMetadata, snapshotMerges)
                        output.fd.sync()
                    }
                    val target = lastWorkbookFile()
                    if (!temp.renameTo(target)) {
                        temp.copyTo(target, overwrite = true)
                        temp.delete()
                    }
                    Log.d("NiceExcel", "Local workbook autosave completed")
                } catch (error: Exception) {
                    Log.e("NiceExcel", "Local workbook autosave failed", error)
                    try { temp.delete() } catch (_: Exception) { }
                }
            }

            try {
                autosaveExecutor.execute(saveTask)
            } catch (_: RejectedExecutionException) {
                // Replace a stale queued snapshot with this newest workbook state.
                autosaveExecutor.queue.poll()
                try {
                    autosaveExecutor.execute(saveTask)
                } catch (error: RejectedExecutionException) {
                    Log.e("NiceExcel", "Local workbook autosave queue is unavailable", error)
                }
            }
        } catch (error: Exception) {
            Log.e("NiceExcel", "Unable to prepare local workbook autosave", error)
        }
    }

    override fun onStop() {
        // Queue a recovery snapshot without performing XLSX serialization/fsync on the UI thread.
        persistLastWorkbook()
        super.onStop()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(themedSurface(Color.rgb(245,247,249))) }
        // Compact spreadsheet-style menu bar replaces the large app title.
        val menuScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(themedColor(Color.rgb(17, 94, 57)))
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(5))
            setBackgroundColor(themedColor(Color.rgb(17, 94, 57)))
        }
        listOf("File", "Home", "Insert", "Format", "Data", "View").forEach { label ->
            val button = tool(label) { showTopMenu(label) }.apply {
                textSize = 15f
                minHeight = dp(40)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                background = roundedToolbarBackground(
                    if (label == activeTopSection) themedColor(Color.rgb(209, 250, 229)) else themedColor(Color.rgb(17, 94, 57)),
                    if (label == activeTopSection) themedColor(Color.rgb(209, 250, 229)) else themedColor(Color.rgb(17, 94, 57)),
                    10
                )
                setTextColor(if (label == activeTopSection) themedColor(Color.rgb(6, 78, 59)) else themedColor(Color.WHITE))
                if (label == activeTopSection) typeface = Typeface.DEFAULT_BOLD
                else typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setOnClickListener {
                    val sameSection = label == activeTopSection
                    if (sameSection && ribbonToolsVisible) {
                        ribbonTools.visibility = android.view.View.GONE
                        (ribbonTools.parent as? android.view.View)?.visibility = android.view.View.GONE
                        ribbonToolsVisible = false
                    } else {
                        activeTopSection = label
                        for (i in 0 until toolbar.childCount) {
                            val tab = toolbar.getChildAt(i) as? TextView ?: continue
                            val active = tab.text.toString() == activeTopSection
                            val tabColor = if (active) themedColor(Color.rgb(209, 250, 229)) else themedColor(Color.rgb(17, 94, 57))
                            tab.background = roundedToolbarBackground(tabColor, tabColor, 10)
                            tab.setTextColor(if (active) themedColor(Color.rgb(6, 78, 59)) else themedColor(Color.WHITE))
                            tab.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        }
                        showTopMenu(label)
                        (ribbonTools.parent as? android.view.View)?.visibility = android.view.View.VISIBLE
                        ribbonTools.visibility = android.view.View.VISIBLE
                        ribbonToolsVisible = true
                    }
                }
            }
            toolbar.addView(button, LinearLayout.LayoutParams(-2, -2))
        }
        menuScroll.addView(toolbar)

        // Keep the section tabs scrollable, but pin Cell Refresh at the far right.
        // The refresh control is a sibling of the scrolling tab strip, so it never moves.
        val sectionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(themedColor(Color.rgb(17, 94, 57)))
        }
        sectionBar.addView(menuScroll, LinearLayout.LayoutParams(0, -2, 1f))
        val cellRefreshButton = TextView(this).apply {
            text = "⟳"
            textSize = 25f
            gravity = Gravity.CENTER
            contentDescription = "Refresh cells grid"
            setTextColor(themedColor(Color.WHITE))
            setPadding(dp(12), dp(2), dp(12), dp(2))
            minWidth = dp(48)
            minHeight = dp(44)
            setOnClickListener { refreshCurrentSheetGrid() }
            setOnLongClickListener {
                Toast.makeText(this@MainActivity, "Refresh cells grid", Toast.LENGTH_SHORT).show()
                true
            }
        }
        sectionBar.addView(cellRefreshButton, LinearLayout.LayoutParams(-2, dp(44)))
        root.addView(sectionBar, LinearLayout.LayoutParams(-1, -2))

        // The active section's tools stay in a slim horizontal row directly below the tabs.
        // This is part of the screen layout, not a dialog, so touching cells won't dismiss it.
        val toolScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setFillViewport(false)
            setBackgroundColor(themedSurface(Color.rgb(232, 240, 235)))
            clipToPadding = false
            overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        ribbonTools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(4), dp(7), dp(4))
            setBackgroundColor(themedSurface(Color.rgb(232, 240, 235)))
        }
        toolScroll.addView(ribbonTools, android.widget.FrameLayout.LayoutParams(-2, dp(42)))
        root.addView(toolScroll, LinearLayout.LayoutParams(-1, dp(44)))
        toolScroll.visibility = android.view.View.GONE

        val formulaBar=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(6),dp(4),dp(6),dp(4)); setBackgroundColor(themedSurface(Color.rgb(255,255,255))) }
        cellName=TextView(this).apply { text=selected; textSize=16f; typeface=Typeface.DEFAULT_BOLD; gravity=Gravity.CENTER; setTextColor(if (darkMode) Color.WHITE else themedColor(Color.rgb(17,94,57))); setPadding(dp(10),dp(11),dp(10),dp(11)); setBackgroundColor(themedSurface(Color.rgb(225,242,232))) }
        formulaBar.addView(cellName)
        formula=EditText(this).apply {
            setSingleLine(true)
            textSize = 16f
            hint = "Enter value or formula"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            isFocusable = true
            isFocusableInTouchMode = true
            isCursorVisible = true
            isLongClickable = true
            setSelectAllOnFocus(false)
            minHeight = dp(44)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            setBackgroundColor(themedSurface(Color.WHITE))
            setTextColor(if (darkMode) Color.WHITE else themedCellTextColor(Color.rgb(24,32,39)))
            setHintTextColor(if (darkMode) Color.rgb(205,215,230) else Color.rgb(126,143,133))
            setText(data[selected].orEmpty())
            // The keyboard action is a formula-apply command only. Ordinary values
            // are committed by the existing keyboard-hidden callback below.
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NONE
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val isFormula = s?.toString()?.trimStart()?.startsWith("=") == true
                    imeOptions = (if (isFormula) android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                        else android.view.inputmethod.EditorInfo.IME_ACTION_NONE) or
                        android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            setOnClickListener {
                requestFocus()
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                    ?.showSoftInput(this, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
            onFocusChangeListener = android.view.View.OnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    // Reuse the established keyboard-hide commit path for both values and formulas.
                    activeInlineCommit = { applyFormula() }
                }
            }
            setOnEditorActionListener { _, actionId, _ ->
                val isFormula = text?.toString()?.trimStart()?.startsWith("=") == true
                if (isFormula &&
                    (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                     actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO)) {
                    applyFormula()
                    clearFocus()
                    true
                } else false
            }
        }
        formulaBar.addView(formula,LinearLayout.LayoutParams(0,-2,1f))
        formulaBar.addView(TextView(this).apply { text="ƒx ▾"; textSize=14f; setTextColor(if (darkMode) Color.WHITE else themedColor(Color.rgb(17,94,57))); setPadding(dp(7),dp(10),dp(7),dp(10)); setOnClickListener { formulaPickerMenu() } })
        root.addView(formulaBar)

        // Keep the column letters and worksheet row 1 outside the vertical scroller.
        // Their horizontal scroll positions are synchronized with the scrolling body.
        // Column letters and frozen row 1 must touch edge-to-edge: no margins,
        // padding, or spacer views between the two header strips.
        columnHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 0)
            clipToPadding = false
        }
        headerHorizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            setPadding(0, 0, 0, 0)
            clipToPadding = false
            clipChildren = false
            addView(columnHeader, FrameLayout.LayoutParams(-2, dp(24)))
        }
        root.addView(headerHorizontal, LinearLayout.LayoutParams(-1, dp(24)).apply {
            setMargins(0, 0, 0, 0)
        })

        frozenFirstRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 0)
            clipToPadding = false
        }
        frozenRowHorizontal = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            setPadding(0, 0, 0, 0)
            clipToPadding = false
            clipChildren = false
            addView(frozenFirstRow, FrameLayout.LayoutParams(-2, dp(24)))
        }
        root.addView(frozenRowHorizontal, LinearLayout.LayoutParams(-1, dp(24)).apply {
            setMargins(0, 0, 0, 0)
        })

        bodyHorizontal = HorizontalScrollView(this).apply { isFillViewport=false; isHorizontalScrollBarEnabled=false }
        grid=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; clipChildren = false; clipToPadding = false }
        val layer = android.widget.FrameLayout(this).apply {
            clipChildren = false
            addView(grid, android.widget.FrameLayout.LayoutParams(-2, -2))
        }
        drawingOverlay = object : android.view.View(this) {
            private val brush = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            private fun polygon(rect: android.graphics.RectF, sides: Int, rotation: Float = -90f): android.graphics.Path {
                val path = android.graphics.Path()
                for (i in 0 until sides) {
                    val angle = Math.toRadians((rotation + i * 360f / sides).toDouble())
                    val x = rect.centerX() + kotlin.math.cos(angle).toFloat() * rect.width() / 2f
                    val y = rect.centerY() + kotlin.math.sin(angle).toFloat() * rect.height() / 2f
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                return path
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                nativeShapes[sheetName].orEmpty().forEach { shape ->
                    val rect = shape.bounds
                    brush.color = shape.fill
                    brush.style = android.graphics.Paint.Style.FILL
                    when (shape.kind) {
                        "Line", "Arrow", "Double arrow" -> Unit
                        "Oval / Circle" -> if (shape.fill != Color.TRANSPARENT) canvas.drawOval(rect, brush)
                        "Triangle" -> if (shape.fill != Color.TRANSPARENT) canvas.drawPath(polygon(rect, 3), brush)
                        "Diamond" -> if (shape.fill != Color.TRANSPARENT) canvas.drawPath(polygon(rect, 4), brush)
                        "Pentagon" -> if (shape.fill != Color.TRANSPARENT) canvas.drawPath(polygon(rect, 5), brush)
                        "Hexagon" -> if (shape.fill != Color.TRANSPARENT) canvas.drawPath(polygon(rect, 6), brush)
                        "Callout" -> if (shape.fill != Color.TRANSPARENT) canvas.drawRoundRect(rect, dp(8).toFloat(), dp(8).toFloat(), brush)
                        "Text box" -> if (shape.fill != Color.TRANSPARENT) canvas.drawRect(rect, brush)
                        "Rounded rectangle" -> if (shape.fill != Color.TRANSPARENT) canvas.drawRoundRect(rect, dp(10).toFloat(), dp(10).toFloat(), brush)
                        else -> if (shape.fill != Color.TRANSPARENT) canvas.drawRect(rect, brush)
                    }
                    brush.color = shape.stroke
                    brush.strokeWidth = shape.strokeWidth
                    brush.style = android.graphics.Paint.Style.STROKE
                    when (shape.kind) {
                        "Line" -> canvas.drawLine(rect.left, rect.top, rect.right, rect.bottom, brush)
                        "Arrow" -> {
                            canvas.drawLine(rect.left, rect.bottom, rect.right, rect.top, brush)
                            val p = android.graphics.Path().apply { moveTo(rect.right, rect.top); lineTo(rect.right-dp(14), rect.top+dp(5)); lineTo(rect.right-dp(5), rect.top+dp(14)); close() }
                            brush.style = android.graphics.Paint.Style.FILL; canvas.drawPath(p, brush)
                        }
                        "Double arrow" -> {
                            canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), brush)
                            canvas.drawLine(rect.left, rect.centerY(), rect.left+dp(12), rect.centerY()-dp(7), brush)
                            canvas.drawLine(rect.left, rect.centerY(), rect.left+dp(12), rect.centerY()+dp(7), brush)
                            canvas.drawLine(rect.right, rect.centerY(), rect.right-dp(12), rect.centerY()-dp(7), brush)
                            canvas.drawLine(rect.right, rect.centerY(), rect.right-dp(12), rect.centerY()+dp(7), brush)
                        }
                        "Oval / Circle" -> canvas.drawOval(rect, brush)
                        "Triangle" -> canvas.drawPath(polygon(rect, 3), brush)
                        "Diamond" -> canvas.drawPath(polygon(rect, 4), brush)
                        "Pentagon" -> canvas.drawPath(polygon(rect, 5), brush)
                        "Hexagon" -> canvas.drawPath(polygon(rect, 6), brush)
                        "Callout" -> { canvas.drawRoundRect(rect, dp(8).toFloat(), dp(8).toFloat(), brush); canvas.drawLine(rect.left+dp(20), rect.bottom, rect.left+dp(9), rect.bottom+dp(12), brush) }
                        "Text box" -> { canvas.drawRect(rect, brush); brush.style = android.graphics.Paint.Style.FILL; brush.textSize = dp(14).toFloat(); canvas.drawText(shape.text, rect.left+dp(7), rect.centerY(), brush) }
                        "Rounded rectangle" -> canvas.drawRoundRect(rect, dp(10).toFloat(), dp(10).toFloat(), brush)
                        else -> canvas.drawRect(rect, brush)
                    }
                    if (selectedNativeShape?.id == shape.id) {
                        brush.color = Color.rgb(40, 120, 220); brush.strokeWidth = dp(2).toFloat()
                        brush.style = android.graphics.Paint.Style.STROKE
                        canvas.drawRect(android.graphics.RectF(rect.left-dp(4), rect.top-dp(4), rect.right+dp(4), rect.bottom+dp(4)), brush)
                        brush.style = android.graphics.Paint.Style.FILL
                        canvas.drawCircle(rect.right, rect.bottom, dp(6).toFloat(), brush)
                    }
                }
            }
            override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
                val items = nativeShapes[sheetName] ?: return false
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        val hit = items.asReversed().firstOrNull { android.graphics.RectF(it.bounds).apply { inset(-dp(12).toFloat(), -dp(12).toFloat()) }.contains(event.x, event.y) }
                        if (hit == null) {
                            // A tap on a worksheet cell/background deselects the last shape.
                            // Clear the blue resize frame immediately, including for the final shape.
                            if (selectedNativeShape != null) {
                                selectedNativeShape = null
                                invalidate()
                            }
                            draggingNativeShape = null
                            resizingNativeShape = false
                            return false
                        }
                        selectedNativeShape = hit; draggingNativeShape = hit
                        resizingNativeShape = kotlin.math.hypot((event.x-hit.bounds.right).toDouble(), (event.y-hit.bounds.bottom).toDouble()) <= dp(20)
                        lastShapeTouchX = event.x; lastShapeTouchY = event.y; invalidate(); return true
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        val shape = draggingNativeShape ?: return false
                        val dx = event.x-lastShapeTouchX; val dy = event.y-lastShapeTouchY
                        val anchor = shape.anchorCell?.let { cellViews[it] }
                        val cellRect = anchor?.let {
                            val cellPos = IntArray(2); val overlayPos = IntArray(2)
                            it.getLocationOnScreen(cellPos); drawingOverlay.getLocationOnScreen(overlayPos)
                            android.graphics.RectF(
                                (cellPos[0] - overlayPos[0]).toFloat(),
                                (cellPos[1] - overlayPos[1]).toFloat(),
                                (cellPos[0] - overlayPos[0] + it.width).toFloat(),
                                (cellPos[1] - overlayPos[1] + it.height).toFloat()
                            )
                        }
                        if (resizingNativeShape) {
                            val minW = minOf(dp(12).toFloat(), cellRect?.width() ?: dp(36).toFloat())
                            val minH = minOf(dp(12).toFloat(), cellRect?.height() ?: dp(28).toFloat())
                            shape.bounds.right = (shape.bounds.right + dx).coerceAtLeast(shape.bounds.left + minW)
                            shape.bounds.bottom = (shape.bounds.bottom + dy).coerceAtLeast(shape.bounds.top + minH)
                            cellRect?.let { shape.bounds.right = shape.bounds.right.coerceAtMost(it.right - dp(2)); shape.bounds.bottom = shape.bounds.bottom.coerceAtMost(it.bottom - dp(2)) }
                        } else {
                            var moveX = dx; var moveY = dy
                            cellRect?.let {
                                moveX = moveX.coerceIn(it.left + dp(2) - shape.bounds.left, it.right - dp(2) - shape.bounds.right)
                                moveY = moveY.coerceIn(it.top + dp(2) - shape.bounds.top, it.bottom - dp(2) - shape.bounds.bottom)
                            }
                            shape.bounds.offset(moveX, moveY)
                        }
                        lastShapeTouchX=event.x; lastShapeTouchY=event.y; invalidate(); return true
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        val changed = draggingNativeShape != null
                        draggingNativeShape = null
                        resizingNativeShape = false
                        // The blue selection frame and resize handle are transient editing
                        // affordances, not part of the saved shape. Never leave them behind.
                        selectedNativeShape = null
                        invalidate()
                        if (changed) persistLastWorkbook()
                        performClick()
                        return true
                    }
                }
                return true
            }
            override fun performClick(): Boolean { super.performClick(); return true }
        }.apply { isClickable = true; isFocusable = true }
        drawingOverlay.setOnLongClickListener {
            selectedNativeShape?.let { showNativeShapeOptions(it) }
            true
        }
        layer.addView(drawingOverlay, android.widget.FrameLayout.LayoutParams(-1, -1))
        bodyHorizontal.addView(layer)
        verticalScroll=ScrollView(this).apply { isFillViewport=true; isVerticalScrollBarEnabled=true; addView(bodyHorizontal) }
        root.addView(verticalScroll,LinearLayout.LayoutParams(-1,0,1f))
        val syncScroll = { source: HorizontalScrollView, targets: List<HorizontalScrollView> ->
            source.setOnScrollChangeListener { _, scrollX, _, _, _ ->
                targets.forEach { target -> if (target.scrollX != scrollX) target.scrollTo(scrollX, 0) }
            }
        }
        syncScroll(headerHorizontal, listOf(frozenRowHorizontal, bodyHorizontal))
        syncScroll(frozenRowHorizontal, listOf(headerHorizontal, bodyHorizontal))
        syncScroll(bodyHorizontal, listOf(headerHorizontal, frozenRowHorizontal))

        val sheetTabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            isFillViewport = false
            overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setBackgroundColor(themedColor(Color.rgb(231,237,233)))
        }
        sheetTabs=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(6),dp(5),dp(6),dp(5))
            setBackgroundColor(themedColor(Color.rgb(231,237,233)))
            layoutParams = FrameLayout.LayoutParams(-2, -2)
        }
        sheetTabsScroll.addView(sheetTabs)
        root.addView(sheetTabsScroll, LinearLayout.LayoutParams(-1, -2))
        status=TextView(this).apply { text="Ready • Offline workbook"; textSize=14f; setTextColor(themedColor(Color.WHITE)); setPadding(dp(10),dp(7),dp(10),dp(7)); setBackgroundColor(if (darkMode) Color.rgb(5,9,18) else Color.rgb(20,30,40)) }
        root.addView(status)
        // Keep all app controls between the Android status and navigation bars.
        // On Android 11+ edge-to-edge is enabled explicitly, and these insets are
        // applied to an outer container rather than shrinking or clipping the grid.
        val systemBarColor = if (darkMode) Color.BLACK
            else dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].primary
        val screenContainer = FrameLayout(this).apply {
            setBackgroundColor(systemBarColor)
            addView(root, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            screenContainer.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
                val imeBottom = if (insets.isVisible(android.view.WindowInsets.Type.ime())) {
                    insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
                } else 0
                view.setPadding(0, bars.top, 0, maxOf(bars.bottom, imeBottom))
                insets
            }
        }
        setContentView(screenContainer)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            screenContainer.requestApplyInsets()
        }
        // Save inline edits when the keyboard is dismissed (including Android navigation Back).
        // Capture the current edit-session token: a delayed callback from an old editor must
        // never commit a newer editor opened while the IME was animating closed/open.
        root.viewTreeObserver.addOnGlobalLayoutListener {
            val visibleNow = isSoftKeyboardVisible()
            if (keyboardWasVisible && !visibleNow) {
                val closingGeneration = inlineEditGeneration
                mainHandler.postDelayed({
                    if (!isFinishing && !isDestroyed && !isSoftKeyboardVisible() &&
                        closingGeneration == inlineEditGeneration) {
                        activeInlineCommit?.invoke()
                    }
                }, 220L)
            }
            keyboardWasVisible = visibleNow
        }
        // Android 13+ uses the predictive/system back dispatcher. Handle it explicitly so
        // Back commits/closes an active cell editor rather than leaving a stale editor alive.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            backInvokedCallback = OnBackInvokedCallback {
                if (editingAddress != null) {
                    activeInlineCommit?.invoke()
                } else {
                    finish()
                }
            }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                backInvokedCallback!!
            )
        }
        render()
    }

    /**
     * Shared visual styling for native dialogs. Only presentation changes here:
     * titles, surfaces, input fields and action buttons; dialog actions remain untouched.
     */
    private fun AlertDialog.Builder.showProfessional(): AlertDialog {
        val dialog = create()
        dialog.setOnShowListener {
            val deepGreen = themedColor(Color.rgb(21, 93, 66))
            val paleGreen = themedColor(Color.rgb(227, 244, 234))
            val ink = themedColor(Color.rgb(31, 45, 38))
            dialog.window?.setBackgroundDrawable(
                GradientDrawable().apply {
                    setColor(themedColor(Color.rgb(250, 252, 250)))
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), themedColor(Color.rgb(210, 225, 216)))
                }
            )
            dialog.window?.decorView?.setPadding(dp(2), dp(2), dp(2), dp(2))

            val titleView = dialog.findViewById<TextView>(androidxResourceId("alertTitle"))
                ?: dialog.findViewById(android.R.id.title)
            titleView?.apply {
                setTextColor(deepGreen)
                textSize = 19f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setPadding(dp(22), dp(18), dp(22), dp(8))
            }
            val messageView = dialog.findViewById<TextView>(android.R.id.message)
            messageView?.apply {
                setTextColor(ink)
                textSize = 14f
                setLineSpacing(dp(2).toFloat(), 1.05f)
            }

            val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            val negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            val neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
            listOf(positive, negative, neutral).forEach { button ->
                button?.apply {
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    isAllCaps = false
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    if (this === positive) {
                        setTextColor(themedColor(Color.WHITE))
                        background = GradientDrawable().apply {
                            setColor(deepGreen)
                            cornerRadius = dp(10).toFloat()
                        }
                    } else {
                        setTextColor(deepGreen)
                        background = GradientDrawable().apply {
                            setColor(paleGreen)
                            cornerRadius = dp(10).toFloat()
                            setStroke(dp(1), themedColor(Color.rgb(190, 220, 202)))
                        }
                    }
                }
            }
            styleDialogInputs(dialog.window?.decorView, ink, deepGreen)
            styleDialogList(dialog.window?.decorView, ink, deepGreen, paleGreen)
        }
        dialog.show()
        return dialog
    }

    private fun androidxResourceId(name: String): Int =
        resources.getIdentifier(name, "id", "android")

    private fun styleDialogInputs(view: android.view.View?, textColor: Int, accent: Int) {
        when (view) {
            is EditText -> view.apply {
                setTextColor(textColor)
                setHintTextColor(themedColor(Color.rgb(126, 143, 133)))
                textSize = 14f
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    setColor(themedColor(Color.WHITE))
                    cornerRadius = dp(9).toFloat()
                    setStroke(dp(1), themedColor(Color.rgb(198, 216, 204)))
                }
            }
            is android.view.ViewGroup -> {
                for (i in 0 until view.childCount) styleDialogInputs(view.getChildAt(i), textColor, accent)
            }
        }
    }

    private fun styleDialogList(view: android.view.View?, textColor: Int, accent: Int, selectedFill: Int) {
        when (view) {
            is ListView -> view.apply {
                divider = ColorDrawable(themedColor(Color.rgb(226, 235, 229)))
                dividerHeight = dp(1)
                selector = GradientDrawable().apply {
                    setColor(selectedFill)
                    cornerRadius = dp(6).toFloat()
                }
                setPadding(dp(6), dp(4), dp(6), dp(4))
            }
            is android.view.ViewGroup -> {
                for (i in 0 until view.childCount) styleDialogList(view.getChildAt(i), textColor, accent, selectedFill)
            }
        }
    }

    private fun roundedToolbarBackground(fillColor: Int, strokeColor: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    private fun showTopMenu(section: String) {
        val items: List<Pair<String, () -> Unit>> = when (section) {
            "File" -> listOf(
                "New workbook" to { newWorkbook() },
                "Open workbook…" to { openMenu() },
                "Save" to { saveMenu() },
                "Save As…" to { saveMenu() },
                "Export CSV…" to { saveCsv() },
                "Export PDF…" to { savePdfMenu() }
            )
            "Home" -> listOf(
                "Undo" to { undo() }, "Redo" to { redo() },
                "Copy selected cell" to { copySelectedCell() },
                "Paste range from clipboard" to { pasteRangeFromClipboard() },
                "Clear selected cell" to { clearSelectedCell() }
            )
            "Insert" -> listOf(
                "Insert 10 rows at selection" to { addRows(10) },
                "Add column at right" to { addColumnAtRight() },
                "Table tools…" to { tableMenu() },
                "Table styles…" to { tableMenu() },
                "Shapes…" to { showNativeShapesMenu() },
                "Symbols…" to { showSymbolPickerMenu() },
                "AI Auto Fill…" to { autoFillDialog() },
                "Clear formatting" to { clearFormattingSelection() }
            )
            "Format" -> listOf(
                "Cells… (selected cell only)" to { formattingMenu(forceCell = true) },
                "Range… (enter range)" to { rangeFormattingInput() },
                "Font size…" to { chooseFontSize() },
                "Alignment…" to { chooseAlignmentForTargets(listOf(selected), selected) },
                "Number format…" to { chooseNumberFormat() },
                "Clear formatting" to { clearFormattingSelection() }
            )
            "Data" -> listOf(
                "Sort column A → Z" to { sortColumn() },
                "Filter column…" to { filterMenu() },
                "Clear filter" to { filterColumn = null; filterText = null; filterCriteria.clear(); filterAllColumns = false; refreshFilterVisibility() },
                "Find / Replace…" to { findReplaceMenu() },
                "Workbook data range info" to { val used = usedRange(); status.text = "Used range: A1:${colName(used.second)}${used.first}" },
                "Clear formatting" to { clearFormattingSelection() }
            )
            "Formula" -> listOf("Insert function…" to { formulaPickerMenu() }, "Formula help" to { formulaHelp() }, "Formula examples" to { formulaHelp() }, "Clear formatting" to { clearFormattingSelection() })
            "View" -> buildList {
                add("Choose Colour • ${dayPalettes[dayPaletteIndex].name}" to { chooseDayPalette() })
                add(if (darkMode) "Switch to Day Theme" to { toggleDarkTheme() } else "Switch to Black Theme" to { toggleDarkTheme() })
                add("Refresh cells grid" to { refreshCurrentSheetGrid() })
                add("Refresh current sheet formulas" to { refreshCurrentSheetFormulas() })
                add("Workbook info" to { status.text = "${sheets.size} sheet(s) • $rowCount rows • Offline workbook" })
                add("Clear formatting" to { clearFormattingSelection() })
            }
            else -> listOf(
                "Workbook info" to { status.text = "${sheets.size} sheet(s) • $rowCount rows • Offline workbook" }
            )
        }
        ribbonTools.removeAllViews()
        val compactLabels = mapOf(
            "New workbook" to "＋ New", "Open workbook…" to "Open", "Save" to "Save", "Save As…" to "Save As",
            "Export CSV…" to "CSV", "Undo" to "↶ Undo", "Redo" to "↷ Redo", "Copy selected cell" to "Copy",
            "Clear selected cell" to "Clear",  "Paste range from clipboard" to "Paste Range",
             "Table tools…" to "Table",
            
            "Insert 10 rows at selection" to "＋ 10 Rows", "Add column at right" to "＋ Column", "Table tools…" to "Table", "Shapes…" to "Shapes", "Symbols…" to "Symbols", "AI Auto Fill…" to "AI-Fill", "Table styles…" to "Styles",
            "Sort column A → Z" to "Sort A→Z", "Filter column…" to "Filter", "Clear filter" to "Clear filter", "Find / Replace…" to "Find",
            "Workbook data range info" to "Range info", "Insert function…" to "ƒx Insert", "Formula help" to "ƒx Help",
            "Workbook info" to "Info", "Refresh current sheet formulas" to "↻ Refresh"
        )
        items.forEach { item ->
            val label = compactLabels[item.first] ?: item.first
            val isEmphasis = item.first == "AI Auto Fill…"
            val button = TextView(this).apply {
                text = label
                contentDescription = item.first
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                maxLines = 1
                setTextColor(if (isEmphasis) themedColor(Color.rgb(25, 74, 132)) else themedColor(Color.rgb(35, 70, 50)))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = roundedToolbarBackground(
                    if (isEmphasis) themedSurface(Color.rgb(219, 234, 254)) else themedSurface(Color.WHITE),
                    if (isEmphasis) themedColor(Color.rgb(147, 197, 253)) else themedColor(Color.rgb(204, 218, 209)),
                    9
                )
                elevation = dp(1).toFloat()
                isClickable = true
                isFocusable = true
                setOnClickListener { item.second.invoke() }
            }
            ribbonTools.addView(button, LinearLayout.LayoutParams(-2, dp(38)).apply {
                marginEnd = dp(6)
            })
        }
    }

    private fun copySelectedCell() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("$sheetName!$selected", data[selected].orEmpty()))
        status.text = "Copied $sheetName!$selected"
    }

    private fun clearFormattingSelection() {
        val targets = selectedRangeCells.toList().ifEmpty { listOf(selected) }
        val label = selectedRangeLabel ?: selected
        AlertDialog.Builder(this).setTitle("Clear formatting")
            .setMessage("Remove formatting from $label? Cell contents and formulas will remain unchanged.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear") { _, _ ->
                targets.forEach { sheetStyles.remove(it) }
                refreshStyledCells(targets)
                status.text = "Formatting cleared: $label"
            }.showProfessional()
    }

    private fun clearSelectedCell() {
        AlertDialog.Builder(this).setTitle("Clear cell")
            .setMessage("Clear contents of $sheetName!$selected?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear") { _, _ ->
                putCell(selected, "")
                render(); formula.setText("")
                status.text = "Cleared $sheetName!$selected"
            }.showProfessional()
    }

    /** Safely paste tab/newline-separated clipboard text into a rectangular range. */
    private fun pasteRangeFromClipboard() {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            val clip = clipboard?.primaryClip
            if (clip == null || clip.itemCount == 0) {
                status.text = "Clipboard is empty. Copy a table first, then tap Paste Range."
                return
            }

            // Android clipboard items can be plain text, styled text, or URI-backed items.
            // Convert safely and report a recoverable message instead of crashing the app.
            val text = try {
                clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            } catch (_: Exception) {
                ""
            }
            if (text.isBlank()) {
                status.text = "Clipboard has no readable text. Copy the table again and retry."
                return
            }

            val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trimEnd('\n')
            val rows = normalized.split('\n').map { line -> line.split('\t') }
            val startMatch = Regex("^([A-Z]+)([1-9][0-9]*)$", RegexOption.IGNORE_CASE).matchEntire(selected)
            if (startMatch == null) {
                status.text = "Select a starting cell first"
                return
            }
            val startCol = columnIndex(startMatch.groupValues[1].uppercase(Locale.ROOT))
            val startRow = startMatch.groupValues[2].toIntOrNull() ?: 1
            val maxCols = rows.maxOfOrNull { it.size } ?: 0
            if (maxCols == 0 || rows.isEmpty()) {
                status.text = "No table data found"
                return
            }
            if (startCol < 0 || startCol + maxCols > maxSupportedColumns) {
                AlertDialog.Builder(this)
                    .setMessage("Pasted data exceeds the ${maxSupportedColumns}-column safety limit.")
                    .setPositiveButton("OK", null).showProfessional()
                return
            }
            ensureColumnCapacity(startCol + maxCols)
            if (startRow < 1 || startRow + rows.size - 1 > 10000) {
                status.text = "Pasted data exceeds the 10,000-row safety limit"
                return
            }

            // Keep one undo snapshot before making any changes.
            formulaDisplayCache.clear()
            undoHistory.getOrPut(sheetName) { mutableListOf() }.add(data.toMap())
            redoHistory.getOrPut(sheetName) { mutableListOf() }.clear()
            // A regular cell edit becomes the newest undo event; discard older symbol-only undo steps.
            symbolUndoHistory.remove(sheetName)
            symbolRedoHistory.remove(sheetName)
            rows.forEachIndexed { ri, row ->
                row.forEachIndexed { ci, value ->
                    val address = "${colName(startCol + ci)}${startRow + ri}"
                    if (value.isEmpty()) data.remove(address) else data[address] = value
                }
            }
            rowCount = max(rowCount, startRow + rows.size - 1)
            selected = "${colName(startCol)}$startRow"
            render()
            cellName.text = selected
            formula.setText(data[selected].orEmpty())
            status.text = "Pasted ${rows.size} rows × $maxCols columns into $sheetName!$selected"
        } catch (e: Exception) {
            // Clipboard failures must never close the workbook.
            status.text = "Paste failed safely: ${e.message ?: "unsupported clipboard content"}"
        }
    }

    private fun selectedRowTextModeMenu() {
        val row = Regex("^[A-Z]+(\\d+)$").matchEntire(selected)?.groupValues?.get(1)?.toIntOrNull()
        if (row == null) {
            status.text = "Select a cell in the row you want to format first"
            return
        }
        val isWrapped = row in wrappedRows
        AlertDialog.Builder(this)
            .setTitle("Row $row text layout")
            .setSingleChoiceItems(arrayOf("Single line (auto-expand column)", "Double line (wrap text)"), if (isWrapped) 1 else 0) { dialog, which ->
                if (which == 1) wrappedRows.add(row) else wrappedRows.remove(row)
                dialog.dismiss()
                render()
                status.text = if (which == 1) "Row $row set to double-line text" else "Row $row set to single-line text"
            }
            .setNegativeButton("Cancel", null)
            .showProfessional()
    }

    private fun newWorkbook() {
        AlertDialog.Builder(this)
            .setTitle("New workbook")
            .setMessage("Create a blank workbook? Current unsaved changes will be cleared.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                sheets.clear(); styles.clear(); formulaDisplayCache.clear(); clearFormulaSpillCache(); columnWidthsBySheet.clear()
                sheetName = "Sheet1"; selected = "A1"; rowCount = 50
                sheets["Sheet1"] = mutableMapOf(); styles["Sheet1"] = mutableMapOf()
                sheets["Sheet2"] = mutableMapOf(); styles["Sheet2"] = mutableMapOf()
                sheets["Sheet3"] = mutableMapOf(); styles["Sheet3"] = mutableMapOf()
                val defaultWidths = List(colLimit) { c -> autoFitWidth(colName(c).length) }
                columnWidthsBySheet["Sheet1"] = defaultWidths
                columnWidthsBySheet["Sheet2"] = defaultWidths
                columnWidthsBySheet["Sheet3"] = defaultWidths
                selectedRangeCells = emptyList(); selectedRangeLabel = null
                render(); cellName.text = selected; formula.setText("")
                status.text = "New blank workbook"
            }.showProfessional()
    }

    private fun tool(label:String, action:()->Unit)=TextView(this).apply {
        text=label; textSize=15f; gravity=Gravity.CENTER; setTextColor(themedColor(Color.WHITE)); setPadding(dp(9),dp(9),dp(9),dp(9)); setOnClickListener { action() }
    }
    private fun ribbonButton(label:String, action:()->Unit)=TextView(this).apply {
        text=label; textSize=14f; gravity=Gravity.CENTER; setTextColor(themedColor(Color.rgb(34,75,54))); setBackgroundColor(themedColor(Color.rgb(236,246,239))); setOnClickListener { action() }
    }

    /** Update only the affected cell views after formatting; avoid touching the whole 1,300-cell grid. */
    private fun refreshStyledCells(addresses: Collection<String>) {
        var needsFullLayout = false
        addresses.forEach { address ->
            val view = cellViews[address] ?: return@forEach
            val text = gridDisplayWithSymbols(address)
            val match = Regex("^([A-Z]+)(\\d+)$").matchEntire(address)
            val col = match?.groupValues?.get(1)?.let { columnIndex(it) } ?: -1
            if (col in lastColumnWidths.indices && text.length * 8 + 20 > lastColumnWidths[col]) {
                needsFullLayout = true
            }
            view.text = text
            val st = sheetStyles[address]
            val cellBackground = when {
                st == null -> themedSurface(Color.WHITE)
                darkMode && st.fillColor == Color.WHITE -> Color.BLACK
                else -> st.fillColor
            }
            // Explicit font colours are user formatting: never auto-replace them
            // with black/white based on fill contrast. Theme colour is only for
            // cells without a saved style.
            view.setTextColor(readableCellTextColor(address, st))
            view.textSize = st?.fontSize ?: defaultCellFontSizeSp()
            view.typeface = Typeface.create(
                Typeface.DEFAULT,
                (if (st?.bold == true) Typeface.BOLD else Typeface.NORMAL) or
                    (if (st?.italic == true) Typeface.ITALIC else Typeface.NORMAL)
            )
            view.paint.isUnderlineText = st?.underline == true
            view.gravity = st?.alignment ?: (Gravity.CENTER_VERTICAL or Gravity.START)
            applyCellBackground(view, address, false)
        }
        selectedCellView = cellViews[selected]
        if (needsFullLayout) render()
    }

    /** Compute filter matches on a worker thread, then apply only if its input is still current. */
    private fun refreshFilterVisibility() {
        val jobId = filterJobId.incrementAndGet()
        val capturedSheet = sheetName
        val capturedRevision = workbookRevision.get()
        val criteria = filterCriteria.toMap().ifEmpty {
            if (filterColumn != null && filterText != null) mapOf(filterColumn!! to filterText!!) else emptyMap()
        }
        val rowLimit = rowCount
        // Snapshot every active column criterion; workers never read mutable workbook maps.
        val columnValues = criteria.mapValues { (col, _) ->
            (2..rowLimit).associateWith { row -> gridDisplay("${col}$row") }
        }
        status.text = if (criteria.isEmpty()) "Clearing filters…" else "Applying filters…"
        try {
            backgroundExecutor.execute {
                try {
                    val headerLimit = tableHeaderRow ?: 1
                    val visibleRows = (2..rowLimit).filter { row ->
                        row <= headerLimit || criteria.all { (col, query) ->
                            matchesColumnFilter(columnValues[col]?.get(row).orEmpty(), query)
                        }
                    }.toSet()
                    mainHandler.post {
                        // Drop stale results after a sheet switch, newer filter, row-count change,
                        // or edits to the filtered column. Never apply yesterday's answer to new data.
                        if (isFinishing || isDestroyed || jobId != filterJobId.get() ||
                            sheetName != capturedSheet || rowCount != rowLimit ||
                            workbookRevision.get() != capturedRevision ||
                            filterCriteria.toMap().ifEmpty {
                                if (filterColumn != null && filterText != null) mapOf(filterColumn!! to filterText!!) else emptyMap()
                            } != criteria) return@post
                        if (columnValues.any { (col, values) ->
                                values.any { (row, value) -> gridDisplay("${col}$row") != value }
                            }) return@post
                        for (i in 0 until grid.childCount) {
                            val rowView = grid.getChildAt(i) as? LinearLayout ?: continue
                            val row = rowView.tag as? Int ?: (i + 2)
                            val wanted = if (row in visibleRows) android.view.View.VISIBLE else android.view.View.GONE
                            if (rowView.visibility != wanted) rowView.visibility = wanted
                        }
                        frozenRowHorizontal.visibility = android.view.View.VISIBLE
                        grid.requestLayout()
                        status.text = if (criteria.isEmpty()) "Filter cleared" else "Filters applied: " + criteria.entries.joinToString(" AND ") { (column, encoded) ->
                            val parts = encoded.split(":", limit = 2)
                            val label = when (parts.firstOrNull()) { "equal" -> "equals"; "starts-with" -> "starts with"; "not-equal" -> "not equal"; "blank" -> "is blank"; else -> "contains" }
                            "$column $label '${parts.getOrElse(1) { "" }}'"
                        }
                        // SUBTOTAL must be recalculated against the rows that remain visible
                        // after this filter operation; ordinary SUM remains unaffected.
                        scheduleFormulaRecalculation()
                    }
                } catch (error: Exception) {
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed && jobId == filterJobId.get() && sheetName == capturedSheet) {
                            status.text = "Filter failed safely: ${error.message ?: "please retry"}"
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            if (!isFinishing && !isDestroyed) status.text = "Filter cancelled; please retry"
        }
    }

    /**
     * Fast post-edit refresh for a single column. Full-sheet refresh scans every stored cell
     * and rewrites all visible layouts; doing that on every edit can make newly typed text
     * appear late on slower phones. Keep auto-width behavior, but scope the work to the edited
     * column and update formulas separately on the background executor.
     */
    /** Keep all cells in an edited row aligned to the row's committed content height. */
    private fun refreshRowHeightInPlace(address: String) {
        val row = cellAddressRowPattern.matchEntire(address)
            ?.groupValues?.get(1)?.toIntOrNull() ?: return
        val height = dp(rowHeightPx(row))
        val rowView = (0 until grid.childCount)
            .asSequence()
            .mapNotNull { grid.getChildAt(it) as? LinearLayout }
            .firstOrNull { (it.tag as? Int) == row }
            ?: if (row == 1) frozenFirstRow else null

        rowView?.let { view ->
            view.layoutParams = (view.layoutParams ?: LinearLayout.LayoutParams(-2, height)).apply {
                this.height = height
            }
            for (i in 0 until view.childCount) {
                val child = view.getChildAt(i)
                child.layoutParams = (child.layoutParams ?: LinearLayout.LayoutParams(dp(48), height)).apply {
                    this.height = height
                }
            }
        }
        val rowPattern = Regex("^[A-Z]+${row}$")
        cellViews.forEach { (cellAddress, view) ->
            if (!rowPattern.matches(cellAddress)) return@forEach
            view.layoutParams = (view.layoutParams ?: LinearLayout.LayoutParams(-2, height)).apply {
                this.height = height
            }
            view.maxLines = rowLineCount(row)
            view.ellipsize = if (view.maxLines == 2) null else android.text.TextUtils.TruncateAt.END
        }
        rowView?.requestLayout()
    }

    private fun refreshEditedCellColumn(address: String) {
        val match = Regex("^([A-Z]+)(\\d+)$").matchEntire(address) ?: return
        val columnName = match.groupValues[1]
        val column = columnIndex(columnName)
        if (column !in 0 until colLimit) return

        var longest = columnName.length
        val addresses = ArrayList<Pair<String, Int>>()
        data.keys.forEach { candidate ->
            val m = Regex("^([A-Z]+)(\\d+)$").matchEntire(candidate) ?: return@forEach
            if (columnIndex(m.groupValues[1]) != column) return@forEach
            val row = m.groupValues[2].toIntOrNull() ?: return@forEach
            addresses.add(candidate to row)
            longest = max(longest, longestLineLength(gridDisplay(candidate)))
        }
        val widthPx = dp(autoFitWidth(longest))
        if (columnHeader.childCount > column + 1) {
            val header = columnHeader.getChildAt(column + 1)
            header.layoutParams = (header.layoutParams ?: LinearLayout.LayoutParams(widthPx, dp(24))).apply { width = widthPx }
        }
        if (frozenFirstRow.childCount > column + 1) {
            val frozen = frozenFirstRow.getChildAt(column + 1)
            frozen.layoutParams = (frozen.layoutParams ?: LinearLayout.LayoutParams(widthPx, dp(24))).apply { width = widthPx }
        }
        addresses.forEach { (cellAddress, row) ->
            val view = cellViews[cellAddress] ?: return@forEach
            view.layoutParams = (view.layoutParams ?: LinearLayout.LayoutParams(widthPx, dp(rowHeightPx(row)))).apply { width = widthPx }
            view.text = gridDisplayWithSymbols(cellAddress)
            view.maxLines = rowLineCount(row)
            view.ellipsize = if (view.maxLines == 2) null else android.text.TextUtils.TruncateAt.END
            applyCellBackground(view, cellAddress, false)
        }
        lastColumnWidths = lastColumnWidths.toMutableList().also { if (column < it.size) it[column] = autoFitWidth(longest) }
        columnWidthsBySheet[sheetName] = lastColumnWidths
        applyMergedCellPresentation()
    }

    /** Refresh existing cells in place, including widths, instead of rebuilding 1,300 TextViews. */
    private fun refreshVisibleCells() {
        val perfStarted = SystemClock.elapsedRealtime()
        val longestByColumn = IntArray(colLimit) { c -> colName(c).length }
        data.keys.forEach { address ->
            val match = cellAddressRowPattern.matchEntire(address) ?: return@forEach
            val column = columnIndex(match.groupValues[1])
            val row = match.groupValues[2].toIntOrNull() ?: return@forEach
            if (column in 0 until colLimit) {
                longestByColumn[column] = max(
                    longestByColumn[column],
                    longestLineLength(gridDisplay(address))
                )
            }
        }
        val columnWidths = longestByColumn.map { autoFitWidth(it) }
        lastColumnWidths = columnWidths
        columnWidthsBySheet[sheetName] = columnWidths

        for (c in 0 until colLimit) {
            val width = dp(columnWidths[c])
            if (columnHeader.childCount > c + 1) {
                val headerCell = columnHeader.getChildAt(c + 1)
                headerCell.layoutParams = (headerCell.layoutParams ?: LinearLayout.LayoutParams(width, dp(24))).apply { this.width = width }
            }
            if (frozenFirstRow.childCount > c + 1) {
                val frozenCell = frozenFirstRow.getChildAt(c + 1)
                frozenCell.layoutParams = (frozenCell.layoutParams ?: LinearLayout.LayoutParams(width, dp(24))).apply {
                    this.width = width
                    height = dp(rowHeightPx(1))
                }
            }
        }
        for (i in 0 until grid.childCount) {
            val rowView = grid.getChildAt(i) as? LinearLayout ?: continue
            val row = rowView.tag as? Int ?: (i + 2)
            val rowHeight = rowHeightPx(row)
            rowView.visibility = if (rowPassesFilter(row)) android.view.View.VISIBLE else android.view.View.GONE
            rowView.layoutParams = (rowView.layoutParams ?: LinearLayout.LayoutParams(-2, dp(rowHeight))).apply { height = dp(rowHeight) }
            rowView.minimumHeight = dp(rowHeight)
            for (c in 0 until minOf(colLimit + 1, rowView.childCount)) {
                val child = rowView.getChildAt(c)
                val width = if (c == 0) dp(48) else dp(columnWidths[c - 1])
                child.layoutParams = (child.layoutParams ?: LinearLayout.LayoutParams(width, dp(rowHeight))).apply {
                    this.width = width
                    height = dp(rowHeight)
                }
            }
        }
        cellViews.forEach { (address, view) ->
            view.text = gridDisplayWithSymbols(address)
            val st = sheetStyles[address]
            // Keep a deliberately selected font colour exactly as chosen.
            view.setTextColor(readableCellTextColor(address, st))
            view.textSize = st?.fontSize ?: defaultCellFontSizeSp()
            view.typeface = Typeface.create(
                Typeface.DEFAULT,
                (if (st?.bold == true) Typeface.BOLD else Typeface.NORMAL) or
                    (if (st?.italic == true) Typeface.ITALIC else Typeface.NORMAL)
            )
            view.paint.isUnderlineText = st?.underline == true
            view.gravity = st?.alignment ?: (Gravity.CENTER_VERTICAL or Gravity.START)
            val row = Regex("^[A-Z]+(\\d+)$").matchEntire(address)?.groupValues?.get(1)?.toIntOrNull()
            view.maxLines = if (row != null) rowLineCount(row) else 1
            view.ellipsize = if (view.maxLines == 2) null else android.text.TextUtils.TruncateAt.END
            applyCellBackground(view, address, false)
        }
        selectedCellView = cellViews[selected]
        applyMergedCellPresentation()
        Log.d("NiceExcelPerf", "refreshVisibleCells sheet=$sheetName cells=${cellViews.size} ms=${SystemClock.elapsedRealtime() - perfStarted}")
    }

    /**
     * Fast sheet switch path: reuse existing grid and cached widths instead of rescanning
     * every workbook address and rewriting every layout parameter. All View mutations stay
     * on the Android main thread. Returns false when a structural render is required.
     */
    private fun refreshSheetInPlaceFast(): Boolean {
        if (cellViews.size != rowCount * colLimit ||
            columnHeader.childCount != colLimit + 1 ||
            frozenFirstRow.childCount != colLimit + 1 ||
            grid.childCount != (rowCount - 1).coerceAtLeast(0)) return false

        val widths = columnWidthsBySheet[sheetName] ?: return false
        if (widths.size != colLimit) return false
        val started = SystemClock.elapsedRealtime()
        workbookRevision.incrementAndGet()
        val previousWidths = lastColumnWidths
        val widthsChanged = previousWidths != widths
        lastColumnWidths = widths

        // Update column widths only when the target sheet's cached widths differ.
        for (c in 0 until colLimit) {
            val width = dp(widths[c])
            if (columnHeader.childCount > c + 1) {
                val v = columnHeader.getChildAt(c + 1)
                if (v.layoutParams.width != width) {
                    v.layoutParams = v.layoutParams.apply { this.width = width }
                }
            }
            if (frozenFirstRow.childCount > c + 1) {
                val v = frozenFirstRow.getChildAt(c + 1)
                val h = dp(rowHeightPx(1))
                if (v.layoutParams.width != width || v.layoutParams.height != h) {
                    v.layoutParams = v.layoutParams.apply { this.width = width; height = h }
                }
            }
        }

        // For a newly created blank sheet, avoid formula evaluation and expensive style lookups.
        val blankSheet = data.isEmpty() && sheetStyles.isEmpty() && wrappedRows.isEmpty()
        val cellRefreshStarted = SystemClock.elapsedRealtime()
        val addressPattern = if (blankSheet) null else Regex("^[A-Z]+(\\d+)$")
        for ((address, view) in cellViews) {
            // Blank-sheet creation is the hottest path: avoid parsing 1,300 cell
            // addresses and touching every TextView property when most are already default.
            if (blankSheet) {
                if (view.text.isNotEmpty()) view.text = ""
                if (view.currentTextColor != themedCellTextColor(Color.rgb(24, 32, 39))) view.setTextColor(themedCellTextColor(Color.rgb(24, 32, 39)))
                if (view.textSize != defaultCellFontSizeSp()) view.textSize = defaultCellFontSizeSp()
                if (view.typeface?.style != Typeface.NORMAL) view.typeface = Typeface.DEFAULT
                if (view.paint.isUnderlineText) view.paint.isUnderlineText = false
                val defaultGravity = Gravity.CENTER_VERTICAL or Gravity.START
                if (view.gravity != defaultGravity) view.gravity = defaultGravity
                if (view.maxLines != 1) view.maxLines = 1
                if (view.ellipsize != android.text.TextUtils.TruncateAt.END) view.ellipsize = android.text.TextUtils.TruncateAt.END
                applyCellBackground(view, address, false)
                continue
            }
            val match = addressPattern!!.matchEntire(address)
            val row = match?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val text = gridDisplayWithSymbols(address)
            if (view.text.toString() != text) view.text = text
            val st = sheetStyles[address]
            // Do not let dark-theme conversion override an explicit cell font colour.
            val textColor = readableCellTextColor(address, st)
            if (view.currentTextColor != textColor) view.setTextColor(textColor)
            val textSize = st?.fontSize ?: defaultCellFontSizeSp()
            if (view.textSize != textSize) view.textSize = textSize
            val style = (if (st?.bold == true) Typeface.BOLD else Typeface.NORMAL) or
                (if (st?.italic == true) Typeface.ITALIC else Typeface.NORMAL)
            if (view.typeface?.style != style) view.typeface = Typeface.create(Typeface.DEFAULT, style)
            if (view.paint.isUnderlineText != (st?.underline == true)) view.paint.isUnderlineText = st?.underline == true
            val gravity = st?.alignment ?: (Gravity.CENTER_VERTICAL or Gravity.START)
            if (view.gravity != gravity) view.gravity = gravity
            val maxLines = rowLineCount(row)
            if (view.maxLines != maxLines) view.maxLines = maxLines
            val desiredEllipsize = if (maxLines == 2) null else android.text.TextUtils.TruncateAt.END
            if (view.ellipsize != desiredEllipsize) view.ellipsize = desiredEllipsize
            applyCellBackground(view, address, false)
        }

        val filterActive = filterCriteria.isNotEmpty() || (filterColumn != null && filterText != null)
        for (i in 0 until grid.childCount) {
            val rowView = grid.getChildAt(i) as? LinearLayout ?: continue
            val row = rowView.tag as? Int ?: (i + 2)
            val height = dp(rowHeightPx(row))
            val rowHeightChanged = rowView.layoutParams.height != height
            if (rowHeightChanged) rowView.layoutParams = rowView.layoutParams.apply { this.height = height }
            if (rowView.minimumHeight != height) rowView.minimumHeight = height
            if (filterActive) {
                val visibility = if (rowPassesFilter(row)) android.view.View.VISIBLE else android.view.View.GONE
                if (rowView.visibility != visibility) rowView.visibility = visibility
            } else if (rowView.visibility != android.view.View.VISIBLE) {
                rowView.visibility = android.view.View.VISIBLE
            }
            // Reconcile every body cell against the target sheet's canonical widths.
            // Do not trust the previous sheet's layout state: a fast switch can reuse
            // TextViews after an earlier edit/refresh changed cached width metadata.
            for (c in 0 until minOf(colLimit + 1, rowView.childCount)) {
                val child = rowView.getChildAt(c)
                val width = dp(if (c == 0) 48 else widths[c - 1])
                if (child.layoutParams.width != width || child.layoutParams.height != height) {
                    child.layoutParams = child.layoutParams.apply { this.width = width; this.height = height }
                }
            }
        }
        val cellRefreshMs = SystemClock.elapsedRealtime() - cellRefreshStarted
        frozenRowHorizontal.visibility = android.view.View.VISIBLE
        selectedCellView = cellViews[selected]
        val tabsStarted = SystemClock.elapsedRealtime()
        renderTabs()
        val tabsMs = SystemClock.elapsedRealtime() - tabsStarted
        grid.requestLayout()
        // After widths are reconciled, keep all three horizontal strips at one
        // clamped scroll position so column edges remain vertically aligned.
        bodyHorizontal.post {
            val alignedX = bodyHorizontal.scrollX
            headerHorizontal.scrollTo(alignedX, 0)
            frozenRowHorizontal.scrollTo(alignedX, 0)
        }
        headerHorizontal.requestLayout()
        frozenRowHorizontal.requestLayout()
        bodyHorizontal.requestLayout()
        Log.d("NiceExcelPerf", "sheetSwitchFast sheet=$sheetName blank=$blankSheet cellRefreshMs=$cellRefreshMs tabsMs=$tabsMs totalMs=${SystemClock.elapsedRealtime() - started}")
        return true
    }

    private fun render() {
        if (::drawingOverlay.isInitialized) drawingOverlay.invalidate()
        cachedExplicitLineCountsByRow = null
        val perfStarted = SystemClock.elapsedRealtime()
        val generation = ++renderGeneration
        // Treat a full/in-place render as a workbook-state boundary. Any background
        // snapshot started before this boundary must revalidate before committing.
        workbookRevision.incrementAndGet()
        val canReuseGrid = cellViews.size == rowCount * colLimit &&
            columnHeader.childCount == colLimit + 1 &&
            frozenFirstRow.childCount == colLimit + 1 &&
            grid.childCount == (rowCount - 1).coerceAtLeast(0)
        if (canReuseGrid) {
            refreshVisibleCells()
            renderTabs()
            scheduleFormulaRecalculationIfNeeded()
            Log.d("NiceExcelPerf", "render sheet=$sheetName mode=reuse ms=${SystemClock.elapsedRealtime() - perfStarted}")
            return
        }
        selectedCellView = null
        cellViews.clear()
        grid.removeAllViews()
        columnHeader.removeAllViews()
        frozenFirstRow.removeAllViews()
        val header=columnHeader
        header.addView(makeCell("",48,true,null))
        // Default width is about three characters. Non-wrapped cell content expands the
        // whole column automatically, one character-space at a time.
        val longestByColumn = IntArray(colLimit) { c -> colName(c).length }
        val cellAddressPattern = Regex("^([A-Z]+)(\\d+)$")
        data.keys.forEach { address ->
            val match = cellAddressPattern.matchEntire(address) ?: return@forEach
            val column = columnIndex(match.groupValues[1])
            val row = match.groupValues[2].toIntOrNull() ?: return@forEach
            if (column in 0 until colLimit) {
                // Multiline cells still participate in auto-fit. Measure the longest
                // individual line, not the combined text including newline characters.
                val shownLength = longestLineLength(gridDisplay(address))
                if (shownLength > longestByColumn[column]) longestByColumn[column] = shownLength
            }
        }
        val columnWidths = longestByColumn.map { longest ->
            autoFitWidth(longest)
        }
        lastColumnWidths = columnWidths
        columnWidthsBySheet[sheetName] = columnWidths
        for(c in 0 until colLimit) {
            val headerCell = makeCell(colName(c),columnWidths[c],true,null)
            headerCell.isClickable = true
            headerCell.isFocusable = true
            headerCell.setOnClickListener {
                if (filterAllColumns) showColumnFilterDialog(colName(c)) else selectColumn(c)
            }
            // Keep the standard Android click sequence. The previous ACTION_UP-only
            // listener consumed the release without a matching DOWN and cancelled clicks
            // on several devices, so All Columns never opened its filter dialog.
            header.addView(headerCell)
        }
        frozenRowHorizontal.visibility = android.view.View.VISIBLE
        if (rowPassesFilter(1)) {
            frozenFirstRow.addView(createRowView(1, columnWidths))
        } else {
            frozenRowHorizontal.visibility = android.view.View.GONE
        }
        // Build only a small batch of rows per display frame. The previous synchronous
        // loop created up to 1,300 TextViews in onCreate()/sheet switches, delaying the
        // first focused window and causing input-dispatch ANRs on slower phones.
        renderTabs()
        appendRowsInBatches(2, columnWidths, generation, perfStarted)
    }

    private fun appendRowsInBatches(
        firstRow: Int,
        columnWidths: List<Int>,
        generation: Int,
        renderStarted: Long
    ) {
        if (generation != renderGeneration || isFinishing || isDestroyed) return
        val lastRow = minOf(rowCount, firstRow + 1) // two worksheet rows per frame
        if (firstRow <= lastRow) {
            for (row in firstRow..lastRow) {
                val rowView = createRowView(row, columnWidths)
                rowView.visibility = if (rowPassesFilter(row)) android.view.View.VISIBLE else android.view.View.GONE
                grid.addView(rowView)
            }
        }
        if (lastRow < rowCount) {
            grid.postOnAnimation {
                appendRowsInBatches(lastRow + 1, columnWidths, generation, renderStarted)
            }
            return
        }

        // Finalize merged-cell overlays and formula work only after all row views exist.
        applyMergedCellPresentation()
        selectedCellView = cellViews[selected]
        scheduleFormulaRecalculationIfNeeded()
        Log.d(
            "NiceExcelPerf",
            "render sheet=$sheetName mode=batched cells=${cellViews.size} ms=${SystemClock.elapsedRealtime() - renderStarted}"
        )
    }

    private fun matchesColumnFilter(value: String, encoded: String): Boolean {
        val parts = encoded.split(":", limit = 2)
        val mode = parts.firstOrNull() ?: "contains"
        val expected = parts.getOrElse(1) { encoded }
        return when (mode) {
            "equal" -> value.equals(expected, ignoreCase = true)
            "starts-with" -> value.trim().startsWith(expected.trim(), ignoreCase = true)
            "not-equal" -> !value.equals(expected, ignoreCase = true)
            "blank" -> value.isBlank()
            else -> value.contains(expected, ignoreCase = true)
        }
    }

    private fun rowPassesFilter(row: Int): Boolean {
        if (row <= (tableHeaderRow ?: 1)) return true
        val criteria = filterCriteria.toMap().ifEmpty {
            if (filterColumn != null && filterText != null) mapOf(filterColumn!! to filterText!!) else emptyMap()
        }
        return criteria.all { (column, query) ->
            matchesColumnFilter(gridDisplay("${column}$row"), query)
        }
    }

    private fun createRowView(row: Int, columnWidths: List<Int>): LinearLayout {
        val rowHeight = rowHeightPx(row)
        // Give the row itself an explicit height matching every child cell. Otherwise
        // Android can measure a wrapped TextView taller than its siblings and expose
        // an inset-looking second rectangle around only the multi-line cells.
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            // Do not baseline-align cells in a row. A two-line TextView has a different
            // baseline from its one-line siblings; baseline alignment vertically offsets
            // its background and creates the apparent extra/inset rectangle.
            setBaselineAligned(false)
            clipChildren = false
            clipToPadding = false
            gravity = Gravity.TOP
            layoutParams = LinearLayout.LayoutParams(-2, dp(rowHeight))
            minimumHeight = dp(rowHeight)
            tag = row
        }
        val rowHeader = makeCell(row.toString(), 48, true, null, rowHeight)
        rowHeader.setOnClickListener { selectRow(row) }
        line.addView(rowHeader)
        for (c in 0 until colLimit) {
            val address = "${colName(c)}$row"
            val cell = makeCell(gridDisplayWithSymbols(address), columnWidths[c], false, address, rowHeight)
            // In All Columns filter mode the frozen worksheet heading row is also
            // a filter target; tapping a heading opens that column's input dialog.
            if (row == 1 && filterAllColumns) {
                cell.isClickable = true
                cell.setOnClickListener { showColumnFilterDialog(colName(c)) }
            }
            line.addView(cell)
        }
        return line
    }

    private fun refreshAfterCellEdit(address: String, value: String): Boolean {
        // Keep the existing grid and keyboard responsive for ordinary edits. Only rebuild
        // the 1,300-view grid when a value needs more width than the current column provides.
        val editedText = gridDisplay(address)
        val match = Regex("^([A-Z]+)(\\d+)$").matchEntire(address) ?: return false
        val col = columnIndex(match.groupValues[1])
        val currentWidth = lastColumnWidths.getOrNull(col) ?: return false
        if (longestLineLength(editedText) * 8 + 20 > currentWidth) return false
        val editedView = cellViews[address] ?: return false
        editedView.text = editedText
        var requiresLayout = false
        // Re-evaluate formula cells in-place so simple dependencies stay current without
        // destroying/recreating every cell view after each Enter key press.
        data.keys.filter { data[it].orEmpty().startsWith("=") }.forEach { formulaAddress ->
            val formulaText = gridDisplay(formulaAddress)
            val formulaMatch = Regex("^([A-Z]+)(\\d+)$").matchEntire(formulaAddress) ?: return@forEach
            val formulaCol = columnIndex(formulaMatch.groupValues[1])
            if (longestLineLength(formulaText) * 8 + 20 > (lastColumnWidths.getOrNull(formulaCol) ?: 0)) {
                requiresLayout = true
            } else {
                cellViews[formulaAddress]?.text = formulaText
            }
        }
        return !requiresLayout
    }

    /** Width is based on the longest visible line in a cell, including multiline cells. */
    private fun longestLineLength(value: String): Int =
        value.split('\n').maxOfOrNull { it.trimEnd('\r').length } ?: 0

    /**
     * Keep exactly 26 worksheet columns (A:Z), but never impose a maximum width.
     * The width grows from the longest line's character count. Saturate only at the
     * platform integer limit to avoid arithmetic overflow on pathological cell text.
     */
    private fun autoFitWidth(characterCount: Int): Int {
        val width = characterCount.toLong() * 8L + 20L
        return max(28, width.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }

    private fun calculatedColumnWidth(column: Int): Int {
        val name = colName(column)
        val longest = data.entries.asSequence()
            .filter { it.key.startsWith(name) && it.key.drop(name.length).toIntOrNull() != null }
            .map { longestLineLength(gridDisplay(it.key)) }
            .maxOrNull() ?: name.length
        // Three-character default; auto-expand by one character-space per extra character.
        return autoFitWidth(longest)
    }

    /** Row height follows explicit newlines in cell values, while preserving the existing
     * two-line row mode. Cap at six visible lines to keep the grid usable on mobile. */
    /**
     * Counts explicit newlines by row with one workbook scan, then serves repeated layout
     * queries in O(1). The cache is invalidated by render() and putCell().
     */
    private fun rowLineCount(row: Int): Int {
        var lineCounts = cachedExplicitLineCountsByRow
        if (lineCounts == null) {
            val counts = HashMap<Int, Int>()
            data.forEach { (address, value) ->
                val match = cellAddressRowPattern.matchEntire(address) ?: return@forEach
                val cellRow = match.groupValues[1].toIntOrNull() ?: return@forEach
                val lines = value.count { ch -> ch == '\n' } + 1
                if (lines > (counts[cellRow] ?: 1)) counts[cellRow] = lines
            }
            lineCounts = counts
            cachedExplicitLineCountsByRow = lineCounts
        }
        val explicitLines = lineCounts[row] ?: 1
        return max(if (row in wrappedRows) 2 else 1, explicitLines).coerceIn(1, 6)
    }

    private fun rowLineCountForEdit(row: Int, editedAddress: String, editedValue: String): Int {
        var lines = if (row in wrappedRows) 2 else 1
        data.forEach { (address, value) ->
            val match = cellAddressRowPattern.matchEntire(address) ?: return@forEach
            if (match.groupValues[1].toIntOrNull() != row || address == editedAddress) return@forEach
            lines = max(lines, value.count { it == '\n' } + 1)
        }
        if (cellAddressRowPattern.matchEntire(editedAddress)?.groupValues?.get(1)?.toIntOrNull() == row) {
            lines = max(lines, editedValue.count { it == '\n' } + 1)
        }
        return lines.coerceIn(1, 6)
    }

    // The 24dp single-line row already contains the desired top/bottom inset.
    // For multiline rows, add only the measured rendered text-line advance (not an
    // arbitrary fixed height). This keeps the free space around the text unchanged.
    /**
     * Readable default worksheet typography scaled to the actual phone width.
     * TextView.textSize is expressed in sp; explicit workbook/user font sizes
     * remain untouched. Keep the base legible on compact phones and enlarge
     * it modestly on wider devices.
     */
    private fun defaultCellFontSizeSp(): Float {
        val metrics = resources.displayMetrics
        val widthDp = metrics.widthPixels / metrics.density
        val scale = (widthDp / 360f).coerceIn(1.0f, 1.16f)
        return 16f * scale
    }

    private fun rowTextLineHeightDp(): Int {
        val paint = android.graphics.Paint().apply {
            textSize = defaultCellFontSizeSp() * resources.displayMetrics.scaledDensity
        }
        val metrics = paint.fontMetricsInt
        val lineHeightPx = ((metrics.descent - metrics.ascent) * 0.97f).toInt()
        return max(1, kotlin.math.ceil(lineHeightPx / resources.displayMetrics.density).toInt())
    }

    private fun rowHeightForLines(lines: Int): Int {
        val safeLines = lines.coerceIn(1, 6)
        return 30 + (safeLines - 1) * rowTextLineHeightDp()
    }

    private fun rowHeightPx(row: Int): Int = rowHeightForLines(rowLineCount(row))

    private fun rowHeightPxForEdit(row: Int, address: String, value: String): Int =
        rowHeightForLines(rowLineCountForEdit(row, address, value))

    /**
     * Display value used only inside the grid. In double-line mode, split at the first
     * whitespace so a row explicitly set to wrap actually displays two lines even when
     * another cell in the same column has caused that column to auto-expand.
     */
    private fun gridDisplay(address: String): String {
        val raw = displayForGrid(address)
        val row = Regex("^[A-Z]+(\\d+)$").matchEntire(address)
            ?.groupValues?.get(1)?.toIntOrNull()
        if (row == null || row !in wrappedRows || raw.contains('\n')) return raw
        val splitAt = raw.indexOfFirst { it.isWhitespace() }
        return if (splitAt > 0 && splitAt < raw.lastIndex) {
            raw.substring(0, splitAt) + "\n" + raw.substring(splitAt + 1).trimStart()
        } else raw
    }

    private fun gridDisplayWithSymbols(address: String): String {
        val base = gridDisplay(address)
        val decoration = cellSymbols[sheetName]?.get(address) ?: return base
        return if (decoration.atEnd) base + decoration.value else decoration.value + base
    }

    private fun makeCell(value:String,width:Int,header:Boolean,key:String?,cellHeight:Int = 24):TextView {
        val tv=TextView(this).apply {
            text=value; textSize=defaultCellFontSizeSp(); gravity=if(header||key==null) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START
            setSingleLine(false)
            val cellRow = key?.let { Regex("^[A-Z]+(\\d+)$").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
            maxLines = if (cellRow != null) rowLineCount(cellRow) else 1
            ellipsize = if (maxLines == 2) null else android.text.TextUtils.TruncateAt.END
            setHorizontallyScrolling(false)
            // Preserve complete glyph ascenders/descenders and use consistent line spacing.
            // Without font padding Android can clip the lower line on some device fonts.
            includeFontPadding = false
            setLineSpacing(0f, 0.97f)
            gravity = if (header || key == null) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(3), 0, dp(3), 0)
            val st = if (key != null) sheetStyles[key] else null
            setTextColor(
                if (header) {
                    if (darkMode) Color.WHITE else dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].ink
                } else if (st != null) {
                    // A saved cell style contains an explicit user-selected font colour.
                    // Do not run it through theme conversion; that turns dark colours white.
                    readableCellTextColor(key, st)
                } else {
                    readableCellTextColor(key, null)
                }
            )
            textSize = st?.fontSize ?: defaultCellFontSizeSp()
            typeface = Typeface.create(Typeface.DEFAULT, (if (st?.bold == true || header) Typeface.BOLD else Typeface.NORMAL) or (if (st?.italic == true) Typeface.ITALIC else Typeface.NORMAL))
            paint.isUnderlineText = st?.underline == true
            gravity = st?.alignment ?: if(header||key==null) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START
            tag = key
            applyCellBackground(this, key, header)
            if (key != null) cellViews[key] = this
            if (key == selected && key != null) selectedCellView = this
            setOnClickListener {
                if (key != null) {
                    val now = SystemClock.elapsedRealtime()
                    val isDoubleTap = lastTapAddress == key && now - lastTapAt <= 350L
                    val keyboardAlreadyOpen = isSoftKeyboardVisible() || keepEditingOnNextCellTap
                    keepEditingOnNextCellTap = false
                    val previousEditorAddress = editingAddress

                    // Route taps during an active edit through one hand-off path.
                    // Do not enqueue a separate startInlineEdit callback for every tap:
                    // rapid taps can race and leave stale editors or IME requests alive.
                    if (previousEditorAddress != null) {
                        if (previousEditorAddress != key) {
                            pendingEditAddress = key
                            lastTapAddress = null
                            lastTapAt = 0L
                            select(key)
                            activeInlineCommitForCellChange?.invoke()
                        }
                        return@setOnClickListener
                    }

                    select(key)
                    if (keyboardAlreadyOpen || isDoubleTap) {
                        lastTapAddress = null
                        lastTapAt = 0L
                        // Open only the most recently tapped cell. A previously queued
                        // hand-off checks editingAddress before opening its target.
                        startInlineEdit(this)
                    } else {
                        lastTapAddress = key
                        lastTapAt = now
                    }
                }
            }
            setOnLongClickListener {
                if (key != null) {
                    lastTapAddress = null
                    lastTapAt = 0L
                    select(key)
                    startInlineEdit(this)
                }
                true
            }
        }
        val lp=LinearLayout.LayoutParams(dp(width),dp(cellHeight)); lp.setMargins(0,0,0,0); tv.layoutParams=lp
        return tv
    }

    private fun renderTabs() {
        sheetTabs.removeAllViews()
        sheets.keys.toList().forEach { name ->
            val t=TextView(this).apply {
                text=name; textSize=15f; gravity=Gravity.CENTER; setPadding(dp(15),dp(9),dp(15),dp(9))
                setTextColor(if(name==sheetName) themedColor(Color.WHITE) else themedColor(Color.rgb(35,70,50)))
                setBackgroundColor(if(name==sheetName) themedColor(Color.rgb(17,94,57)) else themedSurface(Color.rgb(213,229,218)))
                setOnClickListener {
                    if (sheetName == name) return@setOnClickListener

                    // Switching tabs must preserve completed formula results. A sheet
                    // change alone is not a workbook edit and must not restart calculation.
                    sheetName = name
                    selected = "A1"
                    cellName.text = selected
                    formula.setText(data[selected].orEmpty())

                    // Reuse the existing 1,300-cell grid when the target sheet has
                    // cached column widths. This avoids destroying/recreating every TextView
                    // on each tab switch while keeping the workbook formula cache intact.
                    cachedExplicitLineCountsByRow = null
                    if (refreshSheetInPlaceFast()) {
                        scheduleFormulaRecalculationIfNeeded()
                    } else {
                        render()
                    }
                }
                setOnLongClickListener { renameSheet(name); true }
            }
            sheetTabs.addView(t)
        }
        sheetTabs.addView(tool("+") { sheetOptionsMenu() }.apply { setTextColor(themedColor(Color.rgb(17,94,57))) })
    }

    private fun addOneRow() = addRows(1)

    /** Add rows at the end in one operation, rendering at most once for a batch. */
    private fun showNativeShapesMenu() {
        val names = arrayOf("Rectangle", "Rounded rectangle", "Oval / Circle", "Line", "Arrow", "Double arrow", "Triangle", "Diamond", "Hexagon", "Pentagon", "Callout", "Text box")
        AlertDialog.Builder(this).setTitle("Insert shape")
            .setItems(names) { _, which ->
                showRangePlacementDialog("Place " + names[which], "Range") { anchorAddress ->
                    insertNativeShape(names[which], anchorAddress)
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private var rangePlacementAtEnd = false

    /** Start = first cell and End = last cell in row-major range order. */
    private fun showRangePlacementDialog(title: String, fieldLabel: String, onResolved: (String) -> Unit) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        panel.addView(TextView(this).apply {
            text = fieldLabel
            textSize = 13f
            setTextColor(themedColor(Color.rgb(35,70,50)))
        })
        val rangeInput = EditText(this).apply {
            setSingleLine(true)
            textSize = 15f
            hint = "e.g. A1:A20 or B2:F10"
            setText(selectedRangeLabel?.takeIf { selectedRangeCells.isNotEmpty() } ?: selected)
            setSelection(text.length)
        }
        panel.addView(rangeInput, LinearLayout.LayoutParams(-1, dp(48)))
        panel.addView(TextView(this).apply {
            text = "Add at"
            textSize = 13f
            setTextColor(themedColor(Color.rgb(35,70,50)))
            setPadding(0, dp(8), 0, 0)
        })
        val placement = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val startChoice = RadioButton(this).apply { id = android.view.View.generateViewId(); text = "Start" }
        val endChoice = RadioButton(this).apply { id = android.view.View.generateViewId(); text = "End" }
        placement.addView(startChoice)
        placement.addView(endChoice)
        startChoice.isChecked = true
        panel.addView(placement)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(panel)
            .setPositiveButton("Continue") { _, _ ->
                val label = rangeInput.text.toString().trim()
                val cells = parseCellRange(label)
                if (cells.isEmpty()) {
                    status.text = "Invalid range: " + label
                    return@setPositiveButton
                }
                rangePlacementAtEnd = placement.checkedRadioButtonId == endChoice.id
                val target = if (rangePlacementAtEnd) cells.last() else cells.first()
                selectedRangeLabel = label
                selectedRangeCells = cells
                selected = target
                cellName.text = target
                formula.setText(data[target].orEmpty())
                formula.setSelection(formula.text?.length ?: 0)
                onResolved(target)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun insertNativeShape(kind: String, anchorAddress: String = selected) {
        val anchorCell = cellViews[anchorAddress]
        if (anchorCell == null || !::drawingOverlay.isInitialized) {
            status.text = "Select a visible cell before inserting a shape"
            return
        }
        // Resolve the anchor from the actual laid-out cell position. This accounts for
        // variable column widths, row heights, frozen headers and the current scroll offset.
        val cellLocation = IntArray(2)
        val overlayLocation = IntArray(2)
        anchorCell.getLocationOnScreen(cellLocation)
        drawingOverlay.getLocationOnScreen(overlayLocation)
        val left = (cellLocation[0] - overlayLocation[0]).toFloat()
        val top = (cellLocation[1] - overlayLocation[1]).toFloat()
        // Fit the inserted object to the selected cell's actual measured dimensions.
        // A small inset keeps the cell grid visible around the shape.
        val inset = dp(2).toFloat()
        val cellWidth = anchorCell.width.toFloat()
        val cellHeight = anchorCell.height.toFloat()
        if (cellWidth <= inset * 2 || cellHeight <= inset * 2) {
            status.text = "Selected cell is too small for a shape"
            return
        }
        val rect = android.graphics.RectF(left + inset, top + inset, left + cellWidth - inset, top + cellHeight - inset)
        val color = dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].primary
        val shape = NativeShape(java.util.UUID.randomUUID().toString(), kind, rect, Color.TRANSPARENT, color, dp(2).toFloat(), anchorCell = selected)
        nativeShapes.getOrPut(sheetName) { mutableListOf() }.add(shape)
        // Insertion should leave the shape visible without a persistent blue
        // editing frame or resize handle.
        selectedNativeShape = null
        draggingNativeShape = null
        resizingNativeShape = false
        drawingOverlay.invalidate()
        persistLastWorkbook()
        status.text = "$kind inserted at $anchorAddress"
    }

    private fun metadataForSave(): String {
        val root = org.json.JSONObject()
        root.put("niceexcelNativeShapesVersion", 1)
        if (!reportingMetadata.isNullOrBlank()) root.put("legacyReportingMetadata", reportingMetadata)
        val all = org.json.JSONObject()
        nativeShapes.forEach { (sheet, shapes) ->
            val array = org.json.JSONArray()
            shapes.forEach { shape ->
                val item = org.json.JSONObject()
                item.put("id", shape.id); item.put("kind", shape.kind)
                item.put("left", shape.bounds.left.toDouble()); item.put("top", shape.bounds.top.toDouble())
                item.put("right", shape.bounds.right.toDouble()); item.put("bottom", shape.bounds.bottom.toDouble())
                item.put("fill", shape.fill); item.put("stroke", shape.stroke)
                item.put("strokeWidth", shape.strokeWidth.toDouble()); item.put("text", shape.text); item.put("anchorCell", shape.anchorCell ?: "")
                array.put(item)
            }
            all.put(sheet, array)
        }
        root.put("nativeShapes", all)
        val symbolSheets = org.json.JSONObject()
        cellSymbols.forEach { (sheet, symbols) ->
            val cells = org.json.JSONObject()
            symbols.forEach { (address, decoration) ->
                cells.put(address, org.json.JSONObject()
                    .put("value", decoration.value)
                    .put("atEnd", decoration.atEnd))
            }
            symbolSheets.put(sheet, cells)
        }
        root.put("cellSymbols", symbolSheets)
        return root.toString()
    }

    private fun restoreNativeShapesFromMetadata() {
        nativeShapes.clear()
        val raw = reportingMetadata ?: return
        try {
            val root = org.json.JSONObject(raw)
            if (root.optInt("niceexcelNativeShapesVersion", 0) != 1) return
            cellSymbols.clear()
            val symbolSheets = root.optJSONObject("cellSymbols") ?: org.json.JSONObject()
            val symbolSheetKeys = symbolSheets.keys()
            while (symbolSheetKeys.hasNext()) {
                val sheet = symbolSheetKeys.next()
                val cells = symbolSheets.optJSONObject(sheet) ?: continue
                val cellKeys = cells.keys()
                val restored = mutableMapOf<String, CellSymbol>()
                while (cellKeys.hasNext()) {
                    val address = cellKeys.next()
                    val item = cells.optJSONObject(address) ?: continue
                    val value = item.optString("value")
                    if (value.isNotEmpty()) restored[address] = CellSymbol(value, item.optBoolean("atEnd", true))
                }
                if (restored.isNotEmpty()) cellSymbols[sheet] = restored
            }
            val all = root.optJSONObject("nativeShapes") ?: org.json.JSONObject()
            val keys = all.keys()
            while (keys.hasNext()) {
                val sheet = keys.next()
                val array = all.optJSONArray(sheet) ?: continue
                val shapes = mutableListOf<NativeShape>()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val rect = android.graphics.RectF(
                        item.optDouble("left").toFloat(), item.optDouble("top").toFloat(),
                        item.optDouble("right").toFloat(), item.optDouble("bottom").toFloat()
                    )
                    if (rect.width() <= 0f || rect.height() <= 0f) continue
                    shapes.add(NativeShape(
                        item.optString("id", java.util.UUID.randomUUID().toString()),
                        item.optString("kind", "Rectangle"), rect,
                        item.optInt("fill", Color.TRANSPARENT), item.optInt("stroke", Color.rgb(105,55,150)),
                        item.optDouble("strokeWidth", dp(2).toDouble()).toFloat(), item.optString("text", "Text"), item.optString("anchorCell").takeIf { it.isNotBlank() }
                    ))
                }
                nativeShapes[sheet] = shapes
            }
            reportingMetadata = root.optString("legacyReportingMetadata").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            // Older workbooks may contain plain reporting metadata rather than our shape envelope.
        }
    }

    private fun showNativeShapeOptions(shape: NativeShape) {
        val choices = arrayOf("Purple fill", "Light purple fill", "No fill", "Purple outline", "Black outline", "Delete shape")
        AlertDialog.Builder(this).setTitle(shape.kind)
            .setItems(choices) { _, which ->
                when (which) {
                    0 -> shape.fill = Color.rgb(105,55,150)
                    1 -> shape.fill = Color.rgb(237,224,255)
                    2 -> shape.fill = Color.TRANSPARENT
                    3 -> shape.stroke = Color.rgb(105,55,150)
                    4 -> shape.stroke = Color.BLACK
                    5 -> nativeShapes[sheetName]?.removeAll { it.id == shape.id }
                }
                if (which == 5) selectedNativeShape = null
                drawingOverlay.invalidate()
                persistLastWorkbook()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showSymbolPickerMenu() {
        val symbols = linkedMapOf(
            "Currency" to listOf("₹","$","€","£","¥","₩","₽","₺","₫","฿","₱","₦"),
            "Math" to listOf("±","×","÷","≠","≤","≥","≈","∞","√","∑","∏","∫","∆","π","°","µ","‰","∴"),
            "Arrows" to listOf("←","→","↑","↓","↔","↕","↗","↘","↙","↖","⇒","⇐","⇑","⇓"),
            "Checks & stars" to listOf("✓","✔","✗","✘","★","☆","●","○","◆","■","♥","♣","♦","♠"),
            "Greek" to listOf("α","β","γ","δ","ε","ζ","η","θ","λ","μ","π","σ","φ","ω","Α","Β","Γ","Δ","Ω"),
            "Fractions" to listOf("½","⅓","⅔","¼","¾","⅛","⅜","⅝","⅞","¹","²","³","⁴","₁","₂","₃","₄"),
            "Legal & business" to listOf("©","®","™","§","¶","℠","№","℃","℉")
        )
        showRangePlacementDialog("Insert symbol", "Range") { targetAddress ->
            val labels = symbols.keys.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Choose symbol category")
                .setItems(labels) { _, which ->
                    val category = labels[which]
                    val choices = symbols[category].orEmpty().toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle(category)
                        .setItems(choices) { _, index ->
                            val anchor = targetAddress.trim().uppercase(Locale.US)
                            val targets = selectedRangeCells
                                .map { it.trim().uppercase(Locale.US) }
                                .distinct()
                                .ifEmpty { listOf(anchor) }
                            if (targets.isEmpty() || targets.any { !Regex("^[A-Z]+[0-9]+$").matches(it) }) {
                                status.text = "Select a valid cell range to insert the symbol"
                                return@setItems
                            }
                            // Record one undo step for the entire range operation.
                            val history = symbolUndoHistory.getOrPut(sheetName) { mutableListOf() }
                            history.add(cellSymbols[sheetName]?.toMap() ?: emptyMap())
                            symbolRedoHistory.getOrPut(sheetName) { mutableListOf() }.clear()
                            val decorations = cellSymbols.getOrPut(sheetName) { mutableMapOf() }
                            targets.forEach { address ->
                                decorations[address] = CellSymbol(choices[index], rangePlacementAtEnd)
                            }
                            targets.forEach { address ->
                                cellViews[address]?.text = gridDisplayWithSymbols(address)
                            }
                            persistLastWorkbook()
                            val targetLabel = selectedRangeLabel?.takeIf { selectedRangeCells.isNotEmpty() } ?: anchor
                            status.text = "Symbol added visually to $targetLabel · ${targets.size} cells at " +
                                (if (rangePlacementAtEnd) "end" else "start") +
                                ". Cell values and calculations are unchanged."
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun addRows(count: Int) {
        if (count <= 0) return
        val started = SystemClock.elapsedRealtime()
        val oldCount = rowCount
        rowCount += count
        // Batch updates use one render so Add 5/10 does not repeatedly rebuild the UI.
        // If filtering is active, the full render keeps row visibility consistent.
        val fast = filterCriteria.isEmpty() && (filterColumn == null || filterText == null)
        if (fast) {
            for (row in (oldCount + 1)..rowCount) {
                // The add-row footer was removed; append after the last real grid row.
                grid.addView(createRowView(row, lastColumnWidths), grid.childCount)
            }
        } else {
            render()
        }
        status.text = if (count == 1) "Added row $rowCount" else "Added $count rows ($oldCount → $rowCount)"
        Log.d("NiceExcelPerf", "addRows count=$count totalMs=${SystemClock.elapsedRealtime() - started} fastPath=$fast")
        verticalScroll.post { verticalScroll.smoothScrollTo(0, grid.height) }
    }

    private fun duplicateSelectedRowToBottom() {
        val match = Regex("^[A-Z]+(\\d+)$").matchEntire(selected)
        val sourceRow = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (sourceRow == null || sourceRow !in 1..rowCount) {
            status.text = "Select a valid cell first"
            return
        }
        val targetRow = rowCount + 1
        val copiedValues = mutableMapOf<String, String>()
        val copiedStyles = mutableMapOf<String, CellStyle>()
        for (column in 0 until colLimit) {
            val col = colName(column)
            val sourceAddress = "$col$sourceRow"
            val targetAddress = "$col$targetRow"
            data[sourceAddress]?.let { copiedValues[targetAddress] = it }
            sheetStyles[sourceAddress]?.let { copiedStyles[targetAddress] = it.copy() }
        }
        // Prepare row data first, then rebuild once so copied values/styles appear together.
        rowCount = targetRow
        data.putAll(copiedValues)
        sheetStyles.putAll(copiedStyles)
        formulaDisplayCache.clear()
        selected = "A$targetRow"
        cellName.text = selected
        formula.setText(data[selected].orEmpty())
        render()
        status.text = "Duplicated row $sourceRow to row $targetRow"
    }

    private fun clearSelectedRowConfirm() {
        val row = Regex("^[A-Z]+(\\d+)$").matchEntire(selected)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (row == null || row !in 1..rowCount) {
            status.text = "Select a valid cell first"
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Clear row $row?")
            .setMessage("This clears values and formatting in row $row. This action cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear") { _, _ ->
                for (column in 0 until colLimit) {
                    val address = "${colName(column)}$row"
                    data.remove(address)
                    sheetStyles.remove(address)
                }
                wrappedRows.remove(row)
                formulaDisplayCache.clear()
                render()
                formula.setText(data[selected].orEmpty())
                status.text = "Cleared row $row"
            }
            .showProfessional()
    }

    private fun applyCellBackground(view: TextView, address: String?, header: Boolean) {
        val st = if (address != null) sheetStyles[address] else null
        val isSelected = address != null && (address == selected || address in selectedRangeCells)
        // Selection is a border-only visual state. Never replace a cell's
        // saved fill or theme surface just because the user tapped the cell.
        val fill = when {
            header -> if (darkMode) Color.rgb(24, 34, 50) else dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].light
            st != null -> if (darkMode && st.fillColor == Color.WHITE) Color.BLACK else st.fillColor
            else -> themedSurface(Color.WHITE)
        }
        val palette = dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)]
        val isTableBorder = st?.border == true
        val strokeColor = when {
            isSelected -> palette.primary
            isTableBorder -> palette.primary
            else -> if (darkMode) Color.rgb(65,82,106) else palette.gridLine
        }
        // Table borders are drawn as a 1-physical-pixel hairline. Each cell
        // paints its own four edges; using a dp-scaled 2dp stroke on both
        // neighbours made shared edges look like thick doubled separators.
        val strokeWidth = if (isSelected) dp(2) else if (isTableBorder) 1 else dp(1)
        val addressParts = address?.let { Regex("^([A-Z]+)([0-9]+)$").matchEntire(it) }
        val columnIndexForBorder = addressParts?.groupValues?.get(1)?.let { columnIndex(it) } ?: -1
        val rowForBorder = addressParts?.groupValues?.get(2)?.toIntOrNull() ?: -1
        // Keep shared separators thick and also thicken the outer right/bottom edges.
        // The left/top edge is drawn when the adjacent cell is not part of the thick range.
        val thickRight = st?.thickBorder == true
        val thickBottom = st?.thickBorder == true
        val thickTop = st?.thickBorder == true
        val thickLeft = st?.thickBorder == true
        val signature = "$fill|$strokeColor|$strokeWidth|$address|$thickRight|$thickBottom|$thickTop|$thickLeft"
        if (appliedCellBackgrounds[view] == signature) return
        if (st?.thickBorder == true && address != null) {
            view.background = object : android.graphics.drawable.Drawable() {
                private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                override fun draw(canvas: android.graphics.Canvas) {
                    val b = bounds
                    // Drawable bounds do not automatically constrain drawColor().
                    // Paint only this cell so applying borders cannot cover the worksheet.
                    paint.color = fill
                    paint.style = android.graphics.Paint.Style.FILL
                    canvas.drawRect(b, paint)
                    paint.color = strokeColor
                    paint.style = android.graphics.Paint.Style.FILL
                    val hairline = 1f
                    val inner = dp(2).toFloat()
                    val leftNeighbourThick = columnIndexForBorder > 0 &&
                        sheetStyles["${colName(columnIndexForBorder - 1)}$rowForBorder"]?.thickBorder == true
                    val upperNeighbourThick = rowForBorder > 1 &&
                        sheetStyles["${colName(columnIndexForBorder)}${rowForBorder - 1}"]?.thickBorder == true
                    // Paint shared inner separators only from their owning right/bottom
                    // cell. Do not let the next cell's thin left/top edge cover them.
                    if (!upperNeighbourThick) {
                        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.top + if (thickTop) inner else hairline, paint)
                    }
                    if (!leftNeighbourThick) {
                        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.left + if (thickLeft) inner else hairline, b.bottom.toFloat(), paint)
                    }
                    canvas.drawRect(b.right - if (thickRight) inner else hairline, b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), paint)
                    canvas.drawRect(b.left.toFloat(), b.bottom - if (thickBottom) inner else hairline, b.right.toFloat(), b.bottom.toFloat(), paint)
                }
                override fun setAlpha(alpha: Int) { }
                override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { }
                @Suppress("DEPRECATION")
                override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
            }
        } else {
            view.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(fill)
                setStroke(strokeWidth, strokeColor)
            }
        }
        appliedCellBackgrounds[view] = signature
    }

    private fun selectColumn(column: Int) {
        val col = colName(column)
        selectedRangeLabel = "$col:$col"
        selectedRangeCells = (1..rowCount).map { "$col$it" }
        selected = "${col}1"
        cellName.text = selectedRangeLabel
        formula.setText("")
        render()
        status.text = "Selected entire column $col · ${selectedRangeCells.size} cells. Open Format or Range to apply changes."
    }

    private fun selectRow(row: Int) {
        selectedRangeLabel = "$row:$row"
        selectedRangeCells = (0 until colLimit).map { "${colName(it)}$row" }
        selected = "A$row"
        cellName.text = selectedRangeLabel
        formula.setText("")
        render()
        status.text = "Selected entire row $row · ${selectedRangeCells.size} cells. Open Format or Range to apply changes."
    }

    private fun select(address:String) {
        val previousRange = selectedRangeCells
        val previousRangeLabel = selectedRangeLabel
        selectedRangeCells = emptyList()
        selectedRangeLabel = null
        if (selected != address || previousRange.isNotEmpty()) {
            val oldView = selectedCellView
            val oldAddress = selected
            selected = address
            // Remove highlight from every cell in a previously selected column/range.
            previousRange.forEach { cellViews[it]?.let { view -> applyCellBackground(view, it, false) } }
            oldView?.let { applyCellBackground(it, oldAddress, false) }
            selectedCellView = cellViews[address]
            selectedCellView?.let { applyCellBackground(it, address, false) }
        }
        cellName.text = address
        if (editingAddress == null) formula.setText(data[address].orEmpty())
    }

    private fun startInlineEdit(cell: TextView) {
        val address = cell.tag as? String ?: return
        if (editingAddress != null) return
        val parent = cell.parent as? LinearLayout ?: return
        val index = parent.indexOfChild(cell)
        if (index < 0) return
        val params = cell.layoutParams
        val editor = EditText(this).apply {
            // Ordinary text uses a multiline editor: keyboard Enter inserts a newline.
            // Formula input keeps a Done action so Enter commits/evaluates the formula.
            setSingleLine(false)
            textSize = cell.textSize / resources.displayMetrics.scaledDensity
            setText(data[address].orEmpty())
            setTextColor(themedCellTextColor(Color.rgb(24,32,39)))
            setHintTextColor(if (darkMode) Color.rgb(150,165,185) else Color.rgb(126,143,133))
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(false)
            // Center the complete multiline text block just like a normal grid cell.
            // This keeps the top and bottom inset equal to the single-line cell inset.
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            includeFontPadding = false
            setLineSpacing(0f, 0.97f)
            setPadding(dp(3), 0, dp(3), 0)
            setBackgroundColor(themedColor(Color.rgb(207, 239, 220)))
            imeOptions = (if (text.toString().trimStart().startsWith("=")) android.view.inputmethod.EditorInfo.IME_ACTION_DONE else android.view.inputmethod.EditorInfo.IME_ACTION_NONE) or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            minHeight = dp(18)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val action = if (s?.toString()?.trimStart()?.startsWith("=") == true) android.view.inputmethod.EditorInfo.IME_ACTION_DONE else android.view.inputmethod.EditorInfo.IME_ACTION_NONE
                    val nextOptions = action or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    if (imeOptions != nextOptions) imeOptions = nextOptions
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        editor.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                // Keep the entire row at the height required by its tallest cell.
                // Include the live editor value, not only the previously saved workbook data.
                val row = cellAddressRowPattern.matchEntire(address)
                    ?.groupValues?.get(1)?.toIntOrNull() ?: return
                val wantedHeight = dp(rowHeightPxForEdit(row, address, editor.text.toString()))
                val current = editor.layoutParams
                if (current != null && current.height != wantedHeight) {
                    current.height = wantedHeight
                    editor.layoutParams = current
                }
                val rowView = parent
                if (rowView != null) {
                    if (rowView.layoutParams.height != wantedHeight) {
                        rowView.layoutParams = rowView.layoutParams.apply { height = wantedHeight }
                    }
                    rowView.minimumHeight = wantedHeight
                    for (i in 0 until rowView.childCount) {
                        val child = rowView.getChildAt(i)
                        if (child !== editor && child.layoutParams.height != wantedHeight) {
                            child.layoutParams = child.layoutParams.apply { height = wantedHeight }
                        }
                    }
                    rowView.requestLayout()
                }
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        editingAddress = address
        val editGeneration = ++inlineEditGeneration
        parent.removeViewAt(index)
        parent.addView(editor, index, params)
        editor.requestFocus()
        editor.post {
            // Rapid cell switching can finish/remove this editor before the post runs.
            // Do not reopen the IME for a stale editor, even if a cell address is reused.
            if (editGeneration == inlineEditGeneration && editingAddress == address &&
                editor.parent === parent && editor.isAttachedToWindow && !isFinishing && !isDestroyed) {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        var finished = false
        fun finish(save: Boolean, keepKeyboard: Boolean = false) {
            if (finished || editGeneration != inlineEditGeneration) return
            finished = true
            // Invalidate any queued callbacks before changing focus or touching the IME.
            inlineEditGeneration++
            val newValue = editor.text.toString()
            if (save) {
                putCell(address, newValue)
                val row = Regex("^[A-Z]+(\\d+)$").matchEntire(address)?.groupValues?.get(1)?.toIntOrNull()
                if (row != null) {
                    if (newValue.contains('\n')) wrappedRows.add(row) else wrappedRows.remove(row)
                    cachedExplicitLineCountsByRow = null
                }
            }
            editingAddress = null
            activeInlineCommit = null
            activeInlineCommitForCellChange = null
            keepEditingOnNextCellTap = keepKeyboard
            if (!keepKeyboard) {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(editor.windowToken, 0)
            }

            // Restore the original TextView before trying the fast in-place refresh.
            // Previously the editor replaced this view, but the fast path updated the
            // detached TextView and skipped render(), leaving the cell stuck in edit mode.
            val editorIndex = parent.indexOfChild(editor)
            if (editorIndex >= 0) {
                parent.removeViewAt(editorIndex)
                parent.addView(cell, editorIndex, params)
            }
            // If the user tapped another cell while the keyboard is open, prioritize
            // handing focus to that cell. Full width scanning and formula refresh can be
            // comparatively expensive, so do them only after the next editor has opened.
            val nextAddress = pendingEditAddress
            pendingEditAddress = null
            val handoffToNextCell = keepKeyboard && nextAddress != null && nextAddress != address

            if (save) {
                if (handoffToNextCell) {
                    // Update the previous cell's visible value immediately without scanning
                    // every populated cell before the next cursor appears.
                    cell.text = gridDisplayWithSymbols(address)
                } else {
                    refreshEditedCellColumn(address)
                    refreshRowHeightInPlace(address)
                    scheduleFormulaRecalculation(setOf("$sheetName!$address"))
                }
            } else {
                cell.text = gridDisplayWithSymbols(address)
            }
            select(address)
            status.text = if (save) "Updated $sheetName!$address" else "Edit cancelled"

            if (handoffToNextCell) {
                mainHandler.post {
                    val target = cellViews[nextAddress!!]
                    if (target != null && editingAddress == null) {
                        select(nextAddress)
                        startInlineEdit(target)
                        // Preserve auto-width and formula recalculation, but do them after
                        // the destination editor has been created and requested focus.
                        mainHandler.post {
                                        refreshEditedCellColumn(address)
                            refreshRowHeightInPlace(address)
                            scheduleFormulaRecalculation(setOf("$sheetName!$address"))
                        }
                    } else {
                        // If the target view disappeared, refresh only the edited column.
                        refreshEditedCellColumn(address)
                        scheduleFormulaRecalculation(setOf("$sheetName!$address"))
                    }
                }
            }
        }
        // This callback is also used if the keyboard is hidden with the system Back button.
        activeInlineCommit = { finish(true) }
        activeInlineCommitForCellChange = { finish(true, keepKeyboard = true) }
        editor.setOnEditorActionListener { _, actionId, event ->
            val enterPressed =
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT ||
                (event != null && event.keyCode == android.view.KeyEvent.KEYCODE_ENTER &&
                    event.action == android.view.KeyEvent.ACTION_UP)
            if (enterPressed && editor.text.toString().trimStart().startsWith("=")) {
                // Enter on a formula commits/evaluates it; for ordinary text, Enter inserts a newline.
                finish(true)
                true
            } else false
        }
        editor.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_ESCAPE && event.action == android.view.KeyEvent.ACTION_UP) {
                finish(false)
                true
            } else false
        }
        editor.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && editGeneration == inlineEditGeneration) {
                // Focus changes can be emitted during cell hand-off. The session guard ensures
                // this callback cannot finish an editor that has already been replaced.
                finish(true, keepKeyboard = true)
            }
        }
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (editingAddress != null) {
            activeInlineCommit?.invoke()
            return
        }
        super.onBackPressed()
    }

    private fun isSoftKeyboardVisible(): Boolean {
        // getWindowVisibleDisplayFrame can be unreliable with edge-to-edge layouts on
        // recent Android versions. Prefer the IME inset API where available.
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val insets = window.decorView.rootWindowInsets
            if (insets != null && insets.isVisible(android.view.WindowInsets.Type.ime())) return true
        }
        val visible = android.graphics.Rect()
        window.decorView.getWindowVisibleDisplayFrame(visible)
        val totalHeight = window.decorView.rootView.height
        return totalHeight - visible.bottom > dp(120)
    }

    /**
     * Finds cell references used by a formula. Range references are expanded so edits
     * anywhere inside a referenced range invalidate the dependent formula.
     */
    private fun formulaDependencies(
        formulaSheet: String,
        formula: String,
        workbook: Map<String, Map<String, String>>
    ): Set<String> {
        val expression = formula.replace(Regex("\"(?:\"\"|[^\"])*\""), " ")
        val pattern = Regex(
            "(?i)(?:'([^']+)'|([A-Z0-9_]+))!\\$?([A-Z]{1,3})\\$?(\\d+)(?::\\$?([A-Z]{1,3})\\$?(\\d+))?" +
                "|(?<![A-Z0-9_!])\\$?([A-Z]{1,3})\\$?(\\d+)(?::\\$?([A-Z]{1,3})\\$?(\\d+))?"
        )
        val result = linkedSetOf<String>()
        pattern.findAll(expression).forEach { match ->
            val after = expression.substring(match.range.last + 1).trimStart()
            if (after.startsWith("(")) return@forEach // Ignore function names such as LOG10(
            val explicitSheet = match.groupValues[1].ifBlank { match.groupValues[2] }
            val requestedSheet = explicitSheet.ifBlank { formulaSheet }
            val targetSheet = workbook.keys.firstOrNull { it.equals(requestedSheet, ignoreCase = true) } ?: return@forEach
            val startColText = match.groupValues[3].ifBlank { match.groupValues[7] }
            val startRowText = match.groupValues[4].ifBlank { match.groupValues[8] }
            val endColText = match.groupValues[5].ifBlank { match.groupValues[9] }
            val endRowText = match.groupValues[6].ifBlank { match.groupValues[10] }
            val startCol = columnIndex(startColText)
            val startRow = startRowText.toIntOrNull() ?: return@forEach
            val endCol = if (endColText.isBlank()) startCol else columnIndex(endColText)
            val endRow = if (endRowText.isBlank()) startRow else endRowText.toIntOrNull() ?: startRow
            val minCol = minOf(startCol, endCol)
            val maxCol = maxOf(startCol, endCol)
            val minRow = minOf(startRow, endRow)
            val maxRow = maxOf(startRow, endRow)
            if (minRow < 1 || maxRow - minRow > 10000 || maxCol - minCol > 100) return@forEach
            for (row in minRow..maxRow) {
                for (col in minCol..maxCol) result.add("$targetSheet!${colName(col)}$row")
            }
        }
        return result
    }

    /**
     * Recalculate formulas off the UI thread. A null changedCells set is used for
     * initial workbook/sheet calculation. After an edit, only that cell and its
     * transitive formula dependents are recalculated; unrelated formulas are skipped.
     */
    /** Recalculate only when the active sheet has formula cells without a valid cached display. */
    private fun scheduleFormulaRecalculationIfNeeded() {
        val activeCells = sheets[sheetName].orEmpty()
        val needsCalculation = activeCells.any { (address, raw) ->
            if (!raw.trimStart().startsWith("=")) return@any false
            val style = styles[sheetName]?.get(address)
            val key = "$sheetName|$address|$raw|${style?.numberFormat ?: "General"}"
            !formulaDisplayCache.containsKey(key)
        }
        if (needsCalculation) {
            Log.i("NiceExcel-Formula", "HYPERFORMULA_CACHE_MISS sheet=$sheetName action=calculate")
            scheduleFormulaRecalculation()
        } else {
            Log.i("NiceExcel-Formula", "HYPERFORMULA_CACHE_HIT sheet=$sheetName action=skip")
        }
    }

    /** User-triggered refresh: clear this sheet's displayed results and recalculate the workbook. */
    private fun refreshCurrentSheetGrid() {
        val keepSheet = sheetName
        val keepCell = selected
        cachedExplicitLineCountsByRow = null
        if (!refreshSheetInPlaceFast()) render()
        sheetName = keepSheet
        selected = keepCell
        cellName.text = keepCell
        formula.setText(sheets[keepSheet]?.get(keepCell).orEmpty())
        selectedCellView = cellViews[keepCell]
        selectedCellView?.let { applyCellBackground(it, keepCell, false) }
        grid.requestLayout(); grid.invalidate()
        headerHorizontal.post {
            val x = bodyHorizontal.scrollX
            headerHorizontal.scrollTo(x, 0)
            frozenRowHorizontal.scrollTo(x, 0)
            bodyHorizontal.requestLayout()
        }
        headerHorizontal.requestLayout(); frozenRowHorizontal.requestLayout(); bodyHorizontal.requestLayout()
        status.text = "Cells grid refreshed • $keepSheet"
        Toast.makeText(this, "Cells grid refreshed", Toast.LENGTH_SHORT).show()
    }
    private fun refreshCurrentSheetFormulas() {
        val targetSheet = sheetName
        val formulaCells = sheets[targetSheet].orEmpty().filterValues { it.trimStart().startsWith("=") }
        if (formulaCells.isEmpty()) {
            status.text = "No formulas to refresh in $targetSheet"
            Toast.makeText(this, "No formulas in $targetSheet", Toast.LENGTH_SHORT).show()
            return
        }
        val prefix = "$targetSheet|"
        formulaDisplayCache.keys.removeAll { it.startsWith(prefix) }
        val spillPrefix = "$targetSheet!"
        formulaSpillCache.keys.filter { it.startsWith(spillPrefix) }.forEach { formulaSpillCache.remove(it) }
        formulaCells.keys.forEach { address -> cellViews[address]?.text = "…" }
        Log.i("NiceExcel-Formula", "HYPERFORMULA_MANUAL_REFRESH sheet=$targetSheet formulas=${formulaCells.size}")
        status.text = "Refreshing formulas in $targetSheet…"
        scheduleFormulaRecalculation()
    }

    private fun scheduleFormulaRecalculation(changedCells: Set<String>? = null) {
        val jobId = formulaRecalcJobId.incrementAndGet()
        val revision = workbookRevision.get()
        val activeSheet = sheetName
        val allSheetsSnapshot = sheets.mapValues { (_, cells) -> cells.toMap() }
        val stylesSnapshot = styles.mapValues { (_, map) -> map.toMap() }
        val filterActiveForCalculation = filterCriteria.isNotEmpty() || (filterColumn != null && filterText != null)
        val visibleRowsForCalculation = if (filterActiveForCalculation) {
            (1..rowCount).filter { rowPassesFilter(it) }.toSet()
        } else emptySet()
        val visibleRowsBySheet = if (filterActiveForCalculation) mapOf(activeSheet to visibleRowsForCalculation) else emptyMap()
        val allFormulas = allSheetsSnapshot.flatMap { (name, cells) ->
            cells.filterValues { it.trimStart().startsWith("=") }.map { (address, raw) -> Triple(name, address, raw) }
        }
        if (allFormulas.isEmpty()) return
        // Always recalculate the complete workbook snapshot after a committed edit.
        // Dependency-only invalidation can miss INDIRECT/OFFSET, named ranges, dynamic
        // references, and cross-sheet chains; those stale results were showing as FAIL
        // in formula-status/check columns after users edited an otherwise unrelated cell.
        // HyperFormula maintains its dependency graph, so requesting all formula cells
        // does not rebuild the engine when the sheet structure is unchanged.
        val formulas = allFormulas
        Log.i(
            "NiceExcel-Formula",
            "HYPERFORMULA_RECALC_SCOPE changedCells=${changedCells?.size ?: -1} formulas=${formulas.size} mode=FULL_WORKBOOK"
        )
        if (formulas.isEmpty()) return

        try {
            backgroundExecutor.execute {
                val results = linkedMapOf<String, Pair<String, String>>()
                val hyperFormulaCalculation = runCatching {
                    HyperFormulaServiceClient.recalculateSnapshot(
                        this@MainActivity, allSheetsSnapshot, formulas, visibleRowsBySheet
                    )
                }.onFailure { failure ->
                    Log.e("NiceExcel-Formula", "HYPERFORMULA_RUNTIME_FAILURE: no alternate formula engine will be used", failure)
                }.getOrNull()

                fun canonicalFormulaResultMap(source: Map<String, String>): Map<String, String> {
                    val normalized = linkedMapOf<String, String>()
                    source.forEach { (rawKey, value) ->
                        val separator = rawKey.lastIndexOf('!')
                        val key = if (separator > 0 && separator < rawKey.lastIndex) {
                            rawKey.substring(0, separator + 1) +
                                rawKey.substring(separator + 1).uppercase(Locale.US)
                        } else rawKey
                        if (normalized.put(key, value) != null) {
                            Log.w("NiceExcel-Formula", "HYPERFORMULA_DUPLICATE_NORMALIZED_KEY raw=$rawKey normalized=$key")
                        }
                    }
                    return normalized
                }

                val rawResults = hyperFormulaCalculation?.formulaResults.orEmpty()
                val spillResults = canonicalFormulaResultMap(hyperFormulaCalculation?.spillResults.orEmpty())
                val formulaResults = canonicalFormulaResultMap(rawResults)
                val requestedKeys = formulas.map { (name, address, _) -> "$name!${address.uppercase(Locale.US)}" }
                val missingKeys = requestedKeys.filterNot { formulaResults.containsKey(it) }
                Log.i(
                    "NiceExcel-Formula",
                    "HYPERFORMULA_ONLY_RESULT requested=${requestedKeys.size}, returned=${formulaResults.size}, missing=${missingKeys.size}, errors=${requestedKeys.count { formulaResults[it]?.startsWith("#") == true }}"
                )
                if (missingKeys.isNotEmpty()) {
                    Log.e("NiceExcel-Formula", "HYPERFORMULA_ONLY_MISSING cells=${missingKeys.take(40).joinToString(",")}")
                }

                formulas.forEach { (formulaSheet, address, raw) ->
                    if (jobId != formulaRecalcJobId.get() || isFinishing || isDestroyed) return@forEach
                    val st = stylesSnapshot[formulaSheet]?.get(address)
                    val cacheKey = "$formulaSheet|$address|$raw|${st?.numberFormat ?: "General"}"
                    val formulaKey = "$formulaSheet!${address.uppercase(Locale.US)}"
                    val hyperFormulaValue = formulaResults[formulaKey]
                    if (hyperFormulaValue == null) {
                        // A missing engine response is not an Excel formula error.
                        // Keep the last successful cached value (if any) instead of
                        // replacing it with a synthetic #ENGINE! result that can make
                        // workbook status/check columns report a false failure.
                        Log.w(
                            "NiceExcel-Formula",
                            "HYPERFORMULA_RESULT_MISSING sheet=$formulaSheet cell=$address formula=${raw.take(180)} retainingLastKnownValue=true"
                        )
                        return@forEach
                    }
                    val number = hyperFormulaValue.toDoubleOrNull()
                    val rendered = if (number != null) {
                        formatNumber(number, st?.numberFormat ?: "General", hyperFormulaValue)
                    } else {
                        // Genuine HyperFormula values, including Excel errors such as
                        // #DIV/0! and #VALUE!, must pass through unchanged.
                        hyperFormulaValue
                    }
                    Log.i(
                        "NiceExcel-Formula",
                        "FORMULA_VALUE sheet=$formulaSheet cell=$address source=HYPERFORMULA formula=${raw.take(180)} result=${rendered.take(180)}"
                    )
                    results["$formulaSheet!$address"] = cacheKey to rendered
                }

                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    if (jobId != formulaRecalcJobId.get() || revision != workbookRevision.get()) {
                        Log.i(
                            "NiceExcel-Formula",
                            "HYPERFORMULA_STALE_RESULT_IGNORED: job=$jobId currentJob=${formulaRecalcJobId.get()}, revision=$revision currentRevision=${workbookRevision.get()}, sheet=$activeSheet"
                        )
                        return@post
                    }
                    results.forEach { (sheetAddress, result) ->
                        val splitAt = sheetAddress.lastIndexOf('!')
                        if (splitAt <= 0) return@forEach
                        val formulaSheet = sheetAddress.substring(0, splitAt)
                        val address = sheetAddress.substring(splitAt + 1)
                        formulaDisplayCache[result.first] = result.second
                        if (formulaSheet == sheetName) cellViews[address]?.text = gridDisplayWithSymbols(address)
                    }
                    if (hyperFormulaCalculation != null) {
                        // Replace spill cache only after a successful engine response.
                        // A runtime failure must not erase previously calculated FILTER cells.
                        val oldSpillKeys = formulaSpillCache.keys.toList()
                        formulaSpillCache.clear()
                        formulaSpillCache.putAll(spillResults)
                        (oldSpillKeys + formulaSpillCache.keys).toSet().forEach { spillKey ->
                            val splitAt = spillKey.lastIndexOf('!')
                            if (splitAt <= 0) return@forEach
                            val spillSheet = spillKey.substring(0, splitAt)
                            val spillAddress = spillKey.substring(splitAt + 1)
                            if (spillSheet == sheetName && data[spillAddress].isNullOrEmpty()) {
                                cellViews[spillAddress]?.text = gridDisplayWithSymbols(spillAddress)
                            }
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            // A later edit or sheet render can retry; never calculate with a second engine.
        }
    }

    private fun clearFormulaSpillCache() {
        val oldKeys = formulaSpillCache.keys.toList()
        formulaSpillCache.clear()
        oldKeys.forEach { spillKey ->
            val splitAt = spillKey.lastIndexOf('!')
            if (splitAt <= 0) return@forEach
            val spillSheet = spillKey.substring(0, splitAt)
            val spillAddress = spillKey.substring(splitAt + 1)
            if (spillSheet == sheetName && data[spillAddress].isNullOrEmpty()) {
                cellViews[spillAddress]?.text = ""
            }
        }
    }

    private fun putCell(address:String,value:String) {
        cachedExplicitLineCountsByRow = null
        clearFormulaSpillCache()
        workbookRevision.incrementAndGet()
        // Do not clear the whole formula cache here. The edit handler immediately
        // schedules dependency-based recalculation, which invalidates only the
        // edited formula and its transitive dependents. Keeping other entries avoids
        // flashing unrelated formula cells to the pending placeholder (…)
        // and avoids needless memory/CPU work on large workbooks.
        undoHistory.getOrPut(sheetName) { mutableListOf() }.add(data.toMap())
        redoHistory.getOrPut(sheetName) { mutableListOf() }.clear()
        // A regular cell edit becomes the newest undo event; discard older symbol-only undo steps.
        symbolUndoHistory.remove(sheetName)
        symbolRedoHistory.remove(sheetName)
        if (value.isEmpty()) data.remove(address) else data[address]=value
    }

    /** Fill a destination range by detecting a numeric/text series or copying formulas with relative references. */
    private fun autoFillDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val source = EditText(this).apply {
            hint = "Pattern/source range, e.g. A1:A2"
            setSingleLine(true)
            setText(selectedRangeLabel ?: selected)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val destination = EditText(this).apply {
            hint = "Fill range, e.g. A1:A20"
            setSingleLine(true)
            setText(selectedRangeLabel ?: selected)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        panel.addView(TextView(this).apply { text = "Source range contains the pattern or formula. Fill range is the complete area to fill; source cells are kept unchanged." })
        panel.addView(source)
        panel.addView(destination)
        AlertDialog.Builder(this)
            .setTitle("AI Auto Fill")
            .setView(panel)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Fill") { _, _ ->
                val sourceLabel = source.text.toString().trim().uppercase(Locale.ROOT)
                val targetLabel = destination.text.toString().trim().uppercase(Locale.ROOT)
                val sourceCells = parseCellRange(sourceLabel)
                val targetCells = parseCellRange(targetLabel)
                if (sourceCells.isEmpty() || targetCells.isEmpty()) {
                    Toast.makeText(this, "Enter valid ranges within the current sheet", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val sourceParts = sourceLabel.split(":")
                if (sourceParts.size != 2 && sourceCells.size > 1) {
                    Toast.makeText(this, "Use a source range such as A1:A2 or A1:B1", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val sourceSet = sourceCells.toSet()
                if (!sourceSet.all { it in targetCells }) {
                    Toast.makeText(this, "Fill range must include the source range", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val sourceValues = sourceCells.map { data[it].orEmpty() }
                if (sourceValues.isEmpty() || sourceValues.all { it.isBlank() }) {
                    Toast.makeText(this, "Source range has no values or formulas", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val srcFirst = cellPosition(sourceCells.first())
                val srcLast = cellPosition(sourceCells.last())
                val targetPositions = targetCells.mapNotNull { address -> cellPosition(address)?.let { it to address } }
                val vertical = srcFirst != null && srcLast != null && srcFirst.second == srcLast.second && srcFirst.first <= srcLast.first
                val horizontal = srcFirst != null && srcLast != null && srcFirst.first == srcLast.first && srcFirst.second <= srcLast.second
                if (sourceCells.size > 1 && !vertical && !horizontal) {
                    Toast.makeText(this, "Source pattern must be one row or one column", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val orderedTargets = if (vertical) targetPositions.sortedBy { it.first.first } else if (horizontal) targetPositions.sortedBy { it.first.second } else targetPositions.sortedWith(compareBy({ it.first.first }, { it.first.second }))
                val seedNumeric = sourceValues.map { it.toDoubleOrNull() }
                val numericSeries = sourceValues.size >= 2 && seedNumeric.all { it != null } && (vertical || horizontal)
                val numericStep = if (numericSeries) seedNumeric.last()!! - seedNumeric[seedNumeric.lastIndex - 1]!! else 0.0
                val trailingNumber = Regex("^(.*?)(-?\\d+(?:\\.\\d+)?)$")
                val textMatches = sourceValues.map { trailingNumber.matchEntire(it) }
                val textSeries = sourceValues.size >= 2 && textMatches.all { it != null } && (vertical || horizontal) &&
                    textMatches.map { it!!.groupValues[1] }.distinct().size == 1
                val textStep = if (textSeries) (textMatches.last()!!.groupValues[2].toDoubleOrNull() ?: 0.0) - (textMatches[textMatches.lastIndex - 1]!!.groupValues[2].toDoubleOrNull() ?: 0.0) else 0.0
                var filled = 0
                val lastSeedAddress = sourceCells.last()
                val lastSeedPos = cellPosition(lastSeedAddress)
                val lastSeedValue = sourceValues.last()
                undoHistory.getOrPut(sheetName) { mutableListOf() }.add(data.toMap())
                redoHistory.getOrPut(sheetName) { mutableListOf() }.clear()
                // A regular cell edit becomes the newest undo event; discard older symbol-only undo steps.
                symbolUndoHistory.remove(sheetName)
                symbolRedoHistory.remove(sheetName)
                orderedTargets.forEachIndexed { index, pair ->
                    val (pos, address) = pair
                    if (address in sourceSet) return@forEachIndexed
                    val value = when {
                        lastSeedValue.trimStart().startsWith("=") && lastSeedPos != null -> translateFormula(lastSeedValue, lastSeedPos, pos)
                        numericSeries && lastSeedPos != null -> {
                            val distance = if (vertical) pos.first - lastSeedPos.first else pos.second - lastSeedPos.second
                            if (distance <= 0) data[address].orEmpty() else formatAutoFillNumber((seedNumeric.last()!! + numericStep * distance))
                        }
                        textSeries && lastSeedPos != null -> {
                            val distance = if (vertical) pos.first - lastSeedPos.first else pos.second - lastSeedPos.second
                            if (distance <= 0) data[address].orEmpty() else textMatches.last()!!.groupValues[1] + formatAutoFillNumber((textMatches.last()!!.groupValues[2].toDoubleOrNull() ?: 0.0) + textStep * distance)
                        }
                        else -> {
                            // Repeat a single value, or repeat the seed pattern when no trend can be inferred.
                            val seedIndex = if (vertical) (pos.first - srcFirst!!.first).coerceAtLeast(0) % sourceValues.size
                                else if (horizontal) (pos.second - srcFirst!!.second).coerceAtLeast(0) % sourceValues.size
                                else index % sourceValues.size
                            val seedAddress = sourceCells[seedIndex]
                            val seedPos = cellPosition(seedAddress)
                            val valueAtSeed = sourceValues[seedIndex]
                            if (valueAtSeed.trimStart().startsWith("=") && seedPos != null) translateFormula(valueAtSeed, seedPos, pos) else valueAtSeed
                        }
                    }
                    if (value.isNotEmpty()) { data[address] = value; filled++ }
                }
                workbookRevision.incrementAndGet()
                formulaDisplayCache.clear()
                render()
                scheduleFormulaRecalculation()
                status.text = "AI Auto Fill completed: $filled cell(s) filled in $targetLabel"
            }.showProfessional()
    }

    private fun cellPosition(address: String): Pair<Int, Int>? {
        val match = Regex("^([A-Z]+)([0-9]+)$").matchEntire(address.uppercase(Locale.ROOT)) ?: return null
        val row = match.groupValues[2].toIntOrNull()?.minus(1) ?: return null
        val col = columnIndex(match.groupValues[1])
        return if (row >= 0 && col in 0 until colLimit) row to col else null
    }

    private fun translateFormula(formulaText: String, from: Pair<Int, Int>, to: Pair<Int, Int>): String {
        val rowDelta = to.first - from.first
        val colDelta = to.second - from.second
        val reference = Regex("(?<![A-Za-z0-9_.])(?:(\\$?)([A-Za-z]{1,3})(\\$?)([0-9]+))")
        return reference.replace(formulaText) { match ->
            val colAbsolute = match.groupValues[1] == "\$"
            val colName = match.groupValues[2].uppercase(Locale.ROOT)
            val rowAbsolute = match.groupValues[3] == "\$"
            val row = match.groupValues[4].toIntOrNull() ?: return@replace match.value
            val newCol = if (colAbsolute) columnIndex(colName) else columnIndex(colName) + colDelta
            val newRow = if (rowAbsolute) row - 1 else row - 1 + rowDelta
            if (newCol !in 0 until colLimit || newRow < 0) match.value
            else (if (colAbsolute) "\$" else "") + colNameFromIndex(newCol) + (if (rowAbsolute) "\$" else "") + (newRow + 1)
        }
    }

    private fun colNameFromIndex(index: Int): String {
        var n = index + 1
        val out = StringBuilder()
        while (n > 0) { val rem = (n - 1) % 26; out.append(('A'.code + rem).toChar()); n = (n - 1) / 26 }
        return out.reverse().toString()
    }

    private fun formatAutoFillNumber(value: Double): String =
        if (value.isFinite() && value == kotlin.math.floor(value)) value.toLong().toString() else value.toString()

    private fun formulaPickerMenu() {
        val formulas = arrayOf("SUM", "AVERAGE", "COUNT", "COUNTA", "MAX", "MIN", "MEDIAN", "PRODUCT", "IF", "IFERROR", "IFNA", "AND", "OR", "ROUND", "ROUNDUP", "ROUNDDOWN", "ABS", "SQRT", "POWER", "SUMIF", "SUMIFS", "COUNTIF", "COUNTIFS", "AVERAGEIF", "AVERAGEIFS", "MINIFS", "MAXIFS", "CONCAT", "CONCATENATE", "XLOOKUP", "VLOOKUP", "HLOOKUP", "LOOKUP", "INDEX", "MATCH", "CHOOSE", "OFFSET", "INDIRECT", "LEFT", "RIGHT", "MID", "LEN", "TRIM", "UPPER", "LOWER", "PROPER", "TODAY", "NOW", "DATE", "YEAR", "MONTH", "DAY")
        AlertDialog.Builder(this).setTitle("Choose formula")
            .setItems(formulas) { _, which ->
                formula.setText("=" + formulas[which] + "(")
                formula.setSelection(formula.text.length)
                formula.requestFocus()
                status.text = "Formula inserted: ${formulas[which]}"
            }.showProfessional()
    }
    private fun applyFormula() {
        // Consume the formula-bar edit session so the keyboard-hide listener cannot
        // commit the same edit a second time after Done was pressed.
        activeInlineCommit = null
        val editedAddress = selected
        putCell(editedAddress, formula.text.toString())
        // Formula-bar edits use the same dependency-only path as inline cell edits.
        // Avoid render(), because a full render schedules a workbook-wide calculation.
        refreshEditedCellColumn(editedAddress)
        scheduleFormulaRecalculation(setOf("$sheetName!$editedAddress"))
        status.text = "Updated $sheetName!$editedAddress"
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(formula.windowToken, 0)
    }
    private fun undo() {
        val symbolStack = symbolUndoHistory.getOrPut(sheetName) { mutableListOf() }
        if (symbolStack.isNotEmpty()) {
            symbolRedoHistory.getOrPut(sheetName) { mutableListOf() }
                .add(cellSymbols[sheetName]?.toMap() ?: emptyMap())
            val previousSymbols = symbolStack.removeAt(symbolStack.lastIndex)
            cellSymbols[sheetName] = previousSymbols.toMutableMap()
            render()
            persistLastWorkbook()
            status.text = "Undo symbol insertion"
            return
        }
        val stack = undoHistory.getOrPut(sheetName) { mutableListOf() }
        if (stack.isEmpty()) { status.text = "Nothing to undo"; return }
        redoHistory.getOrPut(sheetName) { mutableListOf() }.add(data.toMap())
        val previous = stack.removeAt(stack.lastIndex)
        data.clear(); data.putAll(previous)
        formulaDisplayCache.clear()
        render(); formula.setText(data[selected].orEmpty()); status.text = "Undo complete"
    }
    private fun redo() {
        val symbolStack = symbolRedoHistory.getOrPut(sheetName) { mutableListOf() }
        if (symbolStack.isNotEmpty()) {
            symbolUndoHistory.getOrPut(sheetName) { mutableListOf() }
                .add(cellSymbols[sheetName]?.toMap() ?: emptyMap())
            val nextSymbols = symbolStack.removeAt(symbolStack.lastIndex)
            cellSymbols[sheetName] = nextSymbols.toMutableMap()
            render()
            persistLastWorkbook()
            status.text = "Redo symbol insertion"
            return
        }
        val stack = redoHistory.getOrPut(sheetName) { mutableListOf() }
        if (stack.isEmpty()) { status.text = "Nothing to redo"; return }
        undoHistory.getOrPut(sheetName) { mutableListOf() }.add(data.toMap())
        val next = stack.removeAt(stack.lastIndex)
        data.clear(); data.putAll(next)
        formulaDisplayCache.clear()
        render(); formula.setText(data[selected].orEmpty()); status.text = "Redo complete"
    }
    private fun findReplaceMenu() {
        val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),dp(8),dp(20),0) }
        val find=EditText(this).apply { hint="Find text"; setSingleLine(true) }
        val replace=EditText(this).apply { hint="Replace with"; setSingleLine(true) }
        panel.addView(find); panel.addView(replace)
        AlertDialog.Builder(this).setTitle("Find and replace in $sheetName").setView(panel)
            .setPositiveButton("Replace all") { _,_ ->
                val q=find.text.toString()
                if(q.isNotEmpty()) {
                    var changed=0
                    data.toMap().forEach { (address,value) ->
                        if(value.contains(q,true)) { data[address]=value.replace(q,replace.text.toString(),ignoreCase=true); changed++ }
                    }
                    if (changed > 0) formulaDisplayCache.clear()
                    render(); formula.setText(data[selected].orEmpty()); status.text="Replaced in $changed cell(s)"
                } else status.text="Enter text to find"
            }.setNeutralButton("Find next") { _,_ ->
                val q=find.text.toString()
                val match=data.entries.firstOrNull { (a,v) -> a>selected && v.contains(q,true) }
                    ?: data.entries.firstOrNull { (_,v) -> v.contains(q,true) }
                if(match!=null) { select(match.key); status.text="Found ${match.key}" } else status.text="No match found"
            }.setNegativeButton("Cancel",null).showProfessional()
    }
    private fun addSheet() {
        val started = SystemClock.elapsedRealtime()
        var n=sheets.size+1; var name="Sheet$n"
        while(sheets.containsKey(name)) { n++; name="Sheet$n" }
        // Formula cache keys include the sheet name, so adding a blank sheet must not
        // invalidate formula results cached for every existing sheet.
        sheets[name]=mutableMapOf()
        styles[name]=mutableMapOf()
        mergedRangesBySheet.remove(name)
        wrappedRowsBySheet[name]=mutableSetOf()
        columnWidthsBySheet[name] = List(colLimit) { c -> autoFitWidth(colName(c).length) }
        sheetName=name; selected="A1"
        lastColumnWidths = columnWidthsBySheet[name]!!
        val fast = refreshSheetInPlaceFast()
        if (!fast) render()
        cellName.text=selected; formula.setText("")
        status.text = "Added $name"
        Log.d("NiceExcelPerf", "addSheet totalMs=${SystemClock.elapsedRealtime() - started} fastPath=$fast")
    }
    private fun sheetOptionsMenu() {
        val options = arrayOf("+ Sheet", "Rename current sheet", "Delete current sheet")
        AlertDialog.Builder(this)
            .setTitle("Sheet options • $sheetName")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> addSheet()
                    1 -> renameSheet(sheetName)
                    2 -> deleteCurrentSheet()
                }
            }
            .setNegativeButton("Cancel", null)
            .showProfessional()
    }

    private fun deleteCurrentSheet() {
        if (sheets.size <= 1) {
            status.text = "At least one sheet must remain"
            return
        }
        val deleting = sheetName
        AlertDialog.Builder(this)
            .setTitle("Delete sheet?")
            .setMessage("Delete '$deleting' and its cell data? This cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                val started = SystemClock.elapsedRealtime()
                sheets.remove(deleting)
                styles.remove(deleting)
                mergedRangesBySheet.remove(deleting)
                wrappedRowsBySheet.remove(deleting)
                columnWidthsBySheet.remove(deleting)
                // Remove only the deleted sheet's cached formula results; keep other sheets warm.
                val cachePrefix = "$deleting|"
                formulaDisplayCache.keys.removeAll { it.startsWith(cachePrefix) }
                sheetName = sheets.keys.first()
                selected = "A1"
                cellName.text = selected
                formula.setText(data[selected].orEmpty())
                val fast = refreshSheetInPlaceFast()
                if (!fast) render()
                status.text = "Deleted sheet: $deleting"
                Log.d("NiceExcelPerf", "deleteSheet totalMs=${SystemClock.elapsedRealtime() - started} fastPath=$fast")
            }
            .showProfessional()
    }

    private fun renameSheet(old:String) {
        val input=EditText(this).apply { setText(old) }
        AlertDialog.Builder(this).setTitle("Rename worksheet").setView(input)
            .setPositiveButton("Rename") { _,_ ->
                val name=input.text.toString().trim()
                if(name.isNotEmpty() && !sheets.containsKey(name)) {
                    val rebuilt=linkedMapOf<String,MutableMap<String,String>>()
                    sheets.forEach { (k,v) -> rebuilt[if(k==old) name else k]=v }
                    formulaDisplayCache.clear()
                    val oldMerges = mergedRangesBySheet.remove(old)
                    if (oldMerges != null) mergedRangesBySheet[name] = oldMerges
                    sheets.clear(); sheets.putAll(rebuilt); if(sheetName==old) sheetName=name; renderTabs()
                }
            }.setNegativeButton("Cancel",null).showProfessional()
    }
    private fun formulaHelp() {
        AlertDialog.Builder(this).setTitle("Formula examples")
            .setMessage("Arithmetic: =A1+B1, =B2*C2\nRanges: =SUM(A1:A10)\nFunctions: SUM, AVERAGE, MIN, MAX, COUNT, COUNTA, COUNTIF, COUNTBLANK, SUMIF, IF, AND, OR, PRODUCT, ABS, SQRT, INT, ROUND, ROUNDUP, ROUNDDOWN, MOD, POWER, CEILING, FLOOR")
            .setPositiveButton("OK",null).showProfessional()
    }
    private fun rangeToolsMenu() {
        val input = EditText(this).apply {
            setSingleLine(true)
            hint = "Example: A1:C5, B:B, or 2:8"
            setText(selected)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(4))
            addView(TextView(this@MainActivity).apply {
                text = "Choose cells, rows, or columns. Examples: A1:C5, B:B, 2:8. Next opens text/fill colour and formatting options."
                textSize = 13f
                setTextColor(Color.DKGRAY)
            })
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Apply tools to range")
            .setView(panel)
            .setPositiveButton("Next") { _, _ ->
                val range = parseCellRange(input.text.toString())
                if (range.isEmpty()) {
                    status.text = "Invalid range. Try A1:C5, B:B, or 2:8"
                    Toast.makeText(this, "Invalid range", Toast.LENGTH_SHORT).show()
                } else {
                    showRangeActions(input.text.toString().trim().uppercase(Locale.ROOT), range)
                }
            }
            .setNegativeButton("Cancel", null)
            .showProfessional()
    }

    private fun mergeCellsDialog(vertical: Boolean) {
        val input = EditText(this).apply {
            hint = if (vertical) "Example: A1:A3" else "Example: A1:C1"
            setSingleLine(true)
            setText(selectedRangeLabel ?: selected)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(TextView(this@MainActivity).apply {
                text = if (vertical) "Enter one column range. All cells must contain the same non-empty value." else "Enter one row range. All cells must contain the same non-empty value."
                textSize = 12f
            })
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(if (vertical) "Merge Top to Bottom" else "Merge Left to Right")
            .setView(wrap)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Merge") { _, _ ->
                val range = input.text.toString().trim().uppercase(Locale.ROOT).replace("\$", "")
                val cells = parseCellRange(range)
                val parts = range.split(":")
                val endpoints = if (parts.size == 2) parts else listOf(range, range)
                val m1 = Regex("^([A-Z]+)([0-9]+)$").matchEntire(endpoints[0])
                val m2 = Regex("^([A-Z]+)([0-9]+)$").matchEntire(endpoints[1])
                if (cells.size < 2 || m1 == null || m2 == null) {
                    Toast.makeText(this, "Enter a valid range such as A1:A3 or A1:C1", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val c1 = columnIndex(m1.groupValues[1]); val c2 = columnIndex(m2.groupValues[1])
                val r1 = m1.groupValues[2].toIntOrNull() ?: 0; val r2 = m2.groupValues[2].toIntOrNull() ?: 0
                val shapeOkay = if (vertical) c1 == c2 && r1 < r2 else r1 == r2 && c1 < c2
                if (!shapeOkay) {
                    Toast.makeText(this, if (vertical) "Use a vertical range like A1:A3" else "Use a horizontal range like A1:C1", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val rawValues = cells.map { data[it].orEmpty() }
                if (rawValues.first().isBlank() || rawValues.any { it != rawValues.first() }) {
                    Toast.makeText(this, "Merge cancelled: every adjacent cell must have the same non-empty value", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val targetRange = "${endpoints[0]}:${endpoints[1]}"
                val existing = mergedRangesBySheet.getOrPut(sheetName) { mutableListOf() }
                val overlaps = existing.any { old ->
                    val oldCells = parseCellRange(old)
                    oldCells.any { it in cells }
                }
                if (overlaps) {
                    Toast.makeText(this, "Range overlaps an existing merge. Unmerge it first.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                existing.add(targetRange)
                // Keep a clean in-memory backup of identical values/styles so Unmerge can
                // restore the cells. XLSX writers may omit subordinate values for OOXML compatibility.
                cells.drop(1).forEach { address ->
                    data.remove(address)
                    sheetStyles.remove(address)
                }
                selected = endpoints[0]
                selectedRangeLabel = targetRange
                selectedRangeCells = cells
                cellName.text = selected
                formula.setText(data[selected].orEmpty())
                render()
                status.text = "Merged $targetRange"
            }.showProfessional()
    }

    private fun unmergeCellsDialog() {
        val input = EditText(this).apply {
            hint = "Example: A1:A3"
            setSingleLine(true)
            setText(selectedRangeLabel ?: selected)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        AlertDialog.Builder(this).setTitle("Unmerge range")
            .setMessage("Enter the exact merged range to unmerge.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Unmerge") { _, _ ->
                val range = input.text.toString().trim().uppercase(Locale.ROOT).replace("$", "")
                val removed = mergedRangesBySheet[sheetName]?.remove(range) == true
                if (removed) {
                    val parts = range.split(":")
                    val cells = parseCellRange(range)
                    val anchorAddress = parts.firstOrNull().orEmpty()
                    val anchorValue = data[anchorAddress].orEmpty()
                    val anchorStyle = sheetStyles[anchorAddress]?.copy()
                    // Excel stores only the anchor value in a merged range. Recreate the
                    // identical values on unmerge, matching this app's merge validation rule.
                    if (anchorValue.isNotEmpty()) cells.drop(1).forEach { address ->
                        data[address] = anchorValue
                        if (anchorStyle != null) sheetStyles[address] = anchorStyle.copy()
                    }
                    selectedRangeCells = emptyList(); selectedRangeLabel = null
                    render(); status.text = "Unmerged $range"
                } else {
                    Toast.makeText(this, "Exact merged range not found", Toast.LENGTH_LONG).show()
                }
            }.showProfessional()
    }

    private fun applyMergedCellPresentation() {
        if (cellViews.isEmpty()) return
        // Reset transforms first. Never change layout width/height: each cell lives inside
        // a fixed row/column LinearLayout, and resizing it shifts the grid geometry.
        cellViews.forEach { (address, view) ->
            mergedOriginalTextSizes.putIfAbsent(view, view.textSize)
            view.visibility = android.view.View.VISIBLE
            view.scaleX = 1f
            view.scaleY = 1f
            view.pivotX = 0f
            view.pivotY = 0f
            view.translationX = 0f
            view.translationY = 0f
            view.translationZ = 0f
            view.setTextScaleX(1f)
            val originalTextSize = mergedOriginalTextSizes[view] ?: view.textSize
            view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, originalTextSize)
        }
        for (i in 0 until grid.childCount) {
            (grid.getChildAt(i) as? LinearLayout)?.translationZ = 0f
        }
        mergedRangesBySheet[sheetName].orEmpty().forEach { range ->
            val parts = range.split(":")
            if (parts.size != 2) return@forEach
            val start = Regex("^([A-Z]+)([0-9]+)$").matchEntire(parts[0]) ?: return@forEach
            val end = Regex("^([A-Z]+)([0-9]+)$").matchEntire(parts[1]) ?: return@forEach
            val c1 = columnIndex(start.groupValues[1]); val c2 = columnIndex(end.groupValues[1])
            val r1 = start.groupValues[2].toIntOrNull() ?: return@forEach
            val r2 = end.groupValues[2].toIntOrNull() ?: return@forEach
            if (c1 !in 0 until colLimit || c2 !in 0 until colLimit || r1 !in 1..rowCount || r2 !in 1..rowCount || c1 > c2 || r1 > r2) return@forEach
            val horizontal = r1 == r2 && c2 > c1
            val vertical = c1 == c2 && r2 > r1
            if (!horizontal && !vertical) return@forEach
            val anchor = cellViews[parts[0]] ?: return@forEach
            val baseWidth = dp(lastColumnWidths.getOrElse(c1) { 39 }).coerceAtLeast(1)
            val baseHeight = dp(rowHeightPx(r1)).coerceAtLeast(1)
            val mergedWidth = if (horizontal) (c1..c2).sumOf { dp(lastColumnWidths.getOrElse(it) { 39 }) } else baseWidth
            val mergedHeight = if (vertical) (r1..r2).sumOf { dp(rowHeightPx(it)) } else baseHeight
            val scaleX = mergedWidth.toFloat() / baseWidth
            val scaleY = mergedHeight.toFloat() / baseHeight
            anchor.pivotX = 0f
            anchor.pivotY = 0f
            anchor.scaleX = scaleX
            anchor.scaleY = scaleY
            // Counter-scale the glyphs so the merged cell grows but its text remains normal-sized.
            anchor.setTextScaleX(1f / scaleX.coerceAtLeast(0.01f))
            val originalTextSize = mergedOriginalTextSizes[anchor] ?: anchor.textSize
            anchor.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, originalTextSize / scaleY.coerceAtLeast(0.01f))
            anchor.translationZ = dp(8).toFloat()
            anchor.bringToFront()
            if (horizontal) {
                for (c in c1 + 1..c2) cellViews["${colName(c)}$r1"]?.visibility = android.view.View.INVISIBLE
            } else {
                val rowView = if (r1 == 1) frozenFirstRow else
                    (0 until grid.childCount).asSequence().mapNotNull { grid.getChildAt(it) as? LinearLayout }
                        .firstOrNull { (it.tag as? Int) == r1 }
                rowView?.translationZ = dp(8).toFloat()
                for (r in r1 + 1..r2) cellViews["${colName(c1)}$r"]?.visibility = android.view.View.INVISIBLE
            }
        }
    }

    private fun parseCellRange(raw: String): List<String> {
        val text = raw.trim().uppercase(Locale.ROOT).replace("$", "")
        if (text.isEmpty()) return emptyList()
        val cellPattern = Regex("^([A-Z]+)([0-9]+)$")
        val columnPattern = Regex("^([A-Z]+):([A-Z]+)$")
        val rowPattern = Regex("^([0-9]+):([0-9]+)$")
        val parts = text.split(":")
        if (parts.size == 1) {
            val m = cellPattern.matchEntire(text) ?: return emptyList()
            val col = columnIndex(m.groupValues[1])
            val row = m.groupValues[2].toIntOrNull() ?: return emptyList()
            return if (col in 0 until colLimit && row in 1..rowCount) listOf("${colName(col)}$row") else emptyList()
        }
        if (parts.size != 2) return emptyList()
        val cm = columnPattern.matchEntire(text)
        if (cm != null) {
            val c1 = columnIndex(cm.groupValues[1]); val c2 = columnIndex(cm.groupValues[2])
            if (c1 !in 0 until colLimit || c2 !in 0 until colLimit || c1 > c2) return emptyList()
            return buildList { for (r in 1..rowCount) for (c in c1..c2) add("${colName(c)}$r") }
        }
        val rm = rowPattern.matchEntire(text)
        if (rm != null) {
            val r1 = rm.groupValues[1].toIntOrNull() ?: return emptyList()
            val r2 = rm.groupValues[2].toIntOrNull() ?: return emptyList()
            if (r1 !in 1..rowCount || r2 !in 1..rowCount || r1 > r2) return emptyList()
            return buildList { for (r in r1..r2) for (c in 0 until colLimit) add("${colName(c)}$r") }
        }
        val a = cellPattern.matchEntire(parts[0]) ?: return emptyList()
        val b = cellPattern.matchEntire(parts[1]) ?: return emptyList()
        val c1 = columnIndex(a.groupValues[1]); val c2 = columnIndex(b.groupValues[1])
        val r1 = a.groupValues[2].toIntOrNull() ?: return emptyList()
        val r2 = b.groupValues[2].toIntOrNull() ?: return emptyList()
        if (c1 !in 0 until colLimit || c2 !in 0 until colLimit || r1 !in 1..rowCount || r2 !in 1..rowCount || c1 > c2 || r1 > r2) return emptyList()
        return buildList { for (r in r1..r2) for (c in c1..c2) add("${colName(c)}$r") }
    }

    private fun showRangeActions(
        rangeLabel: String,
        cells: List<String>,
        pendingStyles: MutableMap<String, CellStyle> = cells.associateWith { styleFor(it).copy() }.toMutableMap()
    ) {
        val actions = arrayOf(
            "Text color", "Cell fill color", "Text alignment", "Bold on/off",
            "Italic on/off", "Underline on/off", "Font size", "Number format",
            "Cell borders on/off", "Clear formatting"
        )
        AlertDialog.Builder(this)
            .setTitle("Range $rangeLabel · ${cells.size} cells")
            .setItems(actions) { _, which ->
                fun continueEditing(message: String) {
                    status.text = "$message · Pending changes for $rangeLabel (tap Apply to commit)"
                    showRangeActions(rangeLabel, cells, pendingStyles)
                }
                when (which) {
                    0 -> chooseColor("Text color for $rangeLabel") { color ->
                        cells.forEach { pendingStyles.getValue(it).textColor = color }
                        continueEditing("Text color selected")
                    }
                    1 -> chooseColor("Cell fill for $rangeLabel") { color ->
                        cells.forEach { pendingStyles.getValue(it).fillColor = color }
                        continueEditing("Cell fill selected")
                    }
                    2 -> {
                        val options = arrayOf("Left", "Center", "Right")
                        AlertDialog.Builder(this).setTitle("Alignment for $rangeLabel").setItems(options) { _, index ->
                            val gravity = when (index) { 1 -> Gravity.CENTER; 2 -> Gravity.CENTER_VERTICAL or Gravity.END; else -> Gravity.CENTER_VERTICAL or Gravity.START }
                            cells.forEach { pendingStyles.getValue(it).alignment = gravity }
                            continueEditing("Alignment selected")
                        }.setNegativeButton("Cancel", null).showProfessional()
                    }
                    3 -> { cells.forEach { val st = pendingStyles.getValue(it); st.bold = !st.bold }; continueEditing("Bold toggled") }
                    4 -> { cells.forEach { val st = pendingStyles.getValue(it); st.italic = !st.italic }; continueEditing("Italic toggled") }
                    5 -> { cells.forEach { val st = pendingStyles.getValue(it); st.underline = !st.underline }; continueEditing("Underline toggled") }
                    6 -> {
                        val input = EditText(this).apply {
                            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                            setText(pendingStyles[cells.first()]?.fontSize?.toInt()?.toString() ?: "13")
                            hint = "8–32"
                        }
                        AlertDialog.Builder(this).setTitle("Font size for $rangeLabel").setView(input)
                            .setPositiveButton("Set") { _, _ ->
                                val size = input.text.toString().toFloatOrNull()?.coerceIn(8f, 32f)
                                if (size != null) {
                                    cells.forEach { pendingStyles.getValue(it).fontSize = size }
                                    continueEditing("Font size selected")
                                } else {
                                    Toast.makeText(this, "Enter a font size from 8 to 32", Toast.LENGTH_SHORT).show()
                                    showRangeActions(rangeLabel, cells, pendingStyles)
                                }
                            }.setNegativeButton("Cancel") { _, _ -> showRangeActions(rangeLabel, cells, pendingStyles) }.showProfessional()
                    }
                    7 -> {
                        val opts = arrayOf("General", "Number (2 decimals)", "Percentage", "Currency", "Date (text display)", "Time", "Date & Time", "Text", "Scientific")
                        AlertDialog.Builder(this).setTitle("Number format for $rangeLabel").setItems(opts) { _, index ->
                            cells.forEach { pendingStyles.getValue(it).numberFormat = opts[index] }
                            continueEditing("Number format selected")
                        }.setNegativeButton("Cancel") { _, _ -> showRangeActions(rangeLabel, cells, pendingStyles) }.showProfessional()
                    }
                    8 -> { cells.forEach { val st = pendingStyles.getValue(it); st.border = !st.border }; continueEditing("Borders toggled") }
                    9 -> { cells.forEach { pendingStyles[it] = CellStyle() }; continueEditing("Clear formatting selected") }
                }
            }
            .setPositiveButton("Apply") { _, _ ->
                cells.forEach { address ->
                    val staged = pendingStyles[address]
                    if (staged != null && staged == CellStyle()) sheetStyles.remove(address)
                    else if (staged != null) sheetStyles[address] = staged.copy()
                }
                refreshStyledCells(cells)
                status.text = "Applied all formatting changes to $rangeLabel"
                Toast.makeText(this, "Formatting applied to $rangeLabel", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .showProfessional()
    }

    private fun rangeFormattingInput() {
        val input = EditText(this).apply { hint = "Range e.g. A1:C10"; setSingleLine(true); setText(selectedRangeLabel?.takeIf { it.contains(":") } ?: "") }
        AlertDialog.Builder(this).setTitle("Format a range").setMessage("Enter the cell range to format. All changes can be applied together.").setView(input)
            .setPositiveButton("Continue") { _, _ ->
                val label = input.text.toString().trim().uppercase(Locale.ROOT)
                val cells = parseCellRange(label)
                if (cells.isEmpty() || !label.contains(":")) Toast.makeText(this, "Enter a valid range such as A1:C10", Toast.LENGTH_SHORT).show()
                else showRangeActions(label, cells)
            }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun formattingMenu(forceCell: Boolean = false) {
        val rangeCells = if (forceCell) emptyList() else selectedRangeCells.toList()
        val targetLabel = if (forceCell) selected else (selectedRangeLabel ?: selected)
        val options = arrayOf(
            "Bold on/off", "Italic on/off", "Underline on/off", "Font size", "Text color", "Cell fill color",
            "Alignment", "Number format", "Cell borders", "Clear formatting", "Find / replace"
        )
        AlertDialog.Builder(this).setTitle("Format $targetLabel").setItems(options) { _, which ->
            val targets = if (rangeCells.isNotEmpty()) rangeCells else listOf(selected)
            fun refresh(message: String) { refreshStyledCells(targets); status.text = "$message: $targetLabel" }
            when (which) {
                0 -> { targets.forEach { styleFor(it).bold = !styleFor(it).bold }; refresh("Bold updated") }
                1 -> { targets.forEach { styleFor(it).italic = !styleFor(it).italic }; refresh("Italic updated") }
                2 -> { targets.forEach { styleFor(it).underline = !styleFor(it).underline }; refresh("Underline updated") }
                3 -> if (rangeCells.isNotEmpty()) chooseRangeFontSize(targetLabel, targets) else chooseFontSize()
                4 -> chooseColor("Text color for $targetLabel") { color -> targets.forEach { styleFor(it).textColor = color }; refresh("Text color applied") }
                5 -> chooseColor("Cell fill color for $targetLabel") { color -> targets.forEach { styleFor(it).fillColor = color }; refresh("Cell fill applied") }
                6 -> chooseAlignmentForTargets(targets, targetLabel)
                7 -> if (rangeCells.isNotEmpty()) chooseRangeNumberFormat(targetLabel, targets) else chooseNumberFormat()
                8 -> { targets.forEach { styleFor(it).border = !styleFor(it).border }; refresh("Borders updated") }
                9 -> { targets.forEach { sheetStyles.remove(it) }; refresh("Formatting cleared") }
                10 -> findReplaceMenu()
            }
        }.showProfessional()
    }

    private fun chooseAlignmentForTargets(targets: List<String>, label: String) {
        val opts = arrayOf("Left", "Center", "Right")
        AlertDialog.Builder(this).setTitle("Alignment for $label").setItems(opts) { _, index ->
            val alignment = when (index) { 1 -> Gravity.CENTER; 2 -> Gravity.CENTER_VERTICAL or Gravity.END; else -> Gravity.CENTER_VERTICAL or Gravity.START }
            targets.forEach { styleFor(it).alignment = alignment }
            refreshStyledCells(targets); status.text = "Alignment applied to $label"
        }.showProfessional()
    }

    private fun chooseRangeFontSize(label: String, targets: List<String>) {
        val currentSize = targets.firstOrNull()?.let { styleFor(it).fontSize } ?: 13f
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(currentSize.toInt().toString())
            hint = "8–32"
        }
        AlertDialog.Builder(this).setTitle("Font size for $label").setView(input)
            .setPositiveButton("Apply") { _, _ ->
                val size = input.text.toString().toFloatOrNull()
                if (size == null) {
                    Toast.makeText(this, "Enter a font size from 8 to 32", Toast.LENGTH_SHORT).show()
                } else {
                    targets.forEach { styleFor(it).fontSize = size.coerceIn(8f, 32f) }
                    refreshStyledCells(targets)
                    status.text = "Font size applied to $label"
                }
            }
            .setNegativeButton("Cancel", null).showProfessional()
    }

    private fun chooseRangeNumberFormat(label: String, targets: List<String>) {
        val opts = arrayOf("General", "Number (2 decimals)", "Percentage", "Currency", "Date (text display)", "Time", "Date & Time", "Text", "Scientific")
        AlertDialog.Builder(this).setTitle("Number format for $label").setItems(opts) { _, index ->
            targets.forEach { styleFor(it).numberFormat = opts[index] }
            refreshStyledCells(targets)
            status.text = "Number format applied to $label: ${opts[index]}"
        }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun chooseFontSize() {
        val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(styleFor(selected).fontSize.toInt().toString()); hint = "8–32" }
        AlertDialog.Builder(this).setTitle("Font size").setView(input)
            .setPositiveButton("Apply") { _, _ -> input.text.toString().toFloatOrNull()?.let { styleFor(selected).fontSize = it.coerceIn(8f, 32f) }; refreshStyledCells(listOf(selected)) }
            .setNegativeButton("Cancel", null).showProfessional()
    }

    private fun chooseColor(title: String, apply: (Int) -> Unit) {
        val names = arrayOf(
            "Deep • Blue", "Deep • Orange", "Deep • Gray", "Deep • Gold", "Deep • Sky Blue",
            "Deep • Green", "Deep • Navy", "Deep • Brown", "Deep • Charcoal", "Deep • Mustard",
            "Light • Blue", "Light • Orange", "Light • Gray", "Light • Gold", "Light • Sky Blue",
            "Light • Green", "Light • Periwinkle", "Light • Peach", "Light • Silver", "Light • Yellow"
        )
        val colors = intArrayOf(
            0xFF4472C4.toInt(), 0xFFED7D31.toInt(), 0xFFA5A5A5.toInt(), 0xFFFFC000.toInt(), 0xFF5B9BD5.toInt(),
            0xFF70AD47.toInt(), 0xFF264478.toInt(), 0xFF9E480E.toInt(), 0xFF636363.toInt(), 0xFF997300.toInt(),
            0xFFD9E2F3.toInt(), 0xFFFCE4D6.toInt(), 0xFFEDEDED.toInt(), 0xFFFFF2CC.toInt(), 0xFFDDEBF7.toInt(),
            0xFFE2F0D9.toInt(), 0xFFB4C7E7.toInt(), 0xFFF4B183.toInt(), 0xFFD9D9D9.toInt(), 0xFFFFE699.toInt()
        )
        AlertDialog.Builder(this).setTitle(title).setItems(names) { _, which -> apply(colors[which]); status.text = "$title applied" }.showProfessional()
    }

    private fun chooseAlignment() {
        val opts = arrayOf("Left", "Center", "Right")
        AlertDialog.Builder(this).setTitle("Text alignment").setItems(opts) { _, alignmentIndex ->
            val alignment = when (alignmentIndex) {
                1 -> Gravity.CENTER
                2 -> Gravity.CENTER_VERTICAL or Gravity.END
                else -> Gravity.CENTER_VERTICAL or Gravity.START
            }
            AlertDialog.Builder(this)
                .setTitle("Apply alignment to")
                .setItems(arrayOf("Selected cell only", "Entire column")) { _, scope ->
                    val targets = if (scope == 0) {
                        listOf(selected).also { styleFor(selected).alignment = alignment }
                    } else {
                        val col = Regex("^([A-Z]+)").find(selected)?.groupValues?.get(1) ?: "A"
                        (1..rowCount).map { "$col$it" }.also { addresses -> addresses.forEach { styleFor(it).alignment = alignment } }
                    }
                    refreshStyledCells(targets)
                    status.text = if (scope == 0) "Alignment applied to $selected" else "Alignment applied to column ${Regex("^([A-Z]+)").find(selected)?.groupValues?.get(1) ?: "A"}"
                }.showProfessional()
        }.showProfessional()
    }

    private fun chooseNumberFormat() {
        val opts = arrayOf("General", "Number (2 decimals)", "Percentage", "Currency…", "Date (text display)", "Time", "Date & Time", "Text", "Scientific", "Custom prefix / suffix…")
        AlertDialog.Builder(this).setTitle("Number format").setItems(opts) { _, i ->
            when (i) {
                3 -> chooseCurrencyFormat()
                9 -> customNumberFormatDialog()
                else -> applyNumberFormatToTargets(opts[i])
            }
        }.showProfessional()
    }

    private fun numberFormatTargets(rangeText: String? = null): Pair<String, List<String>>? {
        val label = rangeText?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            ?: selectedRangeLabel?.takeIf { selectedRangeCells.isNotEmpty() }
            ?: selected
        val cells = if (rangeText == null && selectedRangeCells.isNotEmpty()) selectedRangeCells.toList() else parseCellRange(label)
        if (cells.isEmpty()) { status.text = "Invalid range. Example: A1:C10"; return null }
        return label to cells
    }

    private fun applyNumberFormatToTargets(format: String, rangeText: String? = null) {
        val target = numberFormatTargets(rangeText) ?: return
        target.second.forEach { styleFor(it).numberFormat = format }
        refreshStyledCells(target.second)
        status.text = "Number format applied to ${target.first} · ${target.second.size} cells"
    }

    private fun chooseCurrencyFormat() {
        val currencies = listOf(
            Triple("INR · Indian Rupee (₹)", "₹", 2),
            Triple("USD · US Dollar ($)", "$", 2),
            Triple("SAR · Saudi Riyal (ر.س)", "ر.س ", 2),
            Triple("AED · UAE Dirham (د.إ)", "د.إ ", 2),
            Triple("EUR · Euro (€)", "€", 2),
            Triple("GBP · British Pound (£)", "£", 2),
            Triple("JPY · Japanese Yen (¥)", "¥", 0),
            Triple("CNY · Chinese Yuan (CN¥)", "CN¥", 2),
            Triple("CAD · Canadian Dollar (C$)", "C$", 2),
            Triple("AUD · Australian Dollar (A$)", "A$", 2),
            Triple("CHF · Swiss Franc (CHF)", "CHF ", 2),
            Triple("PKR · Pakistani Rupee (₨)", "₨", 2),
            Triple("BDT · Bangladeshi Taka (৳)", "৳", 2),
            Triple("LKR · Sri Lankan Rupee (රු)", "රු ", 2),
            Triple("NPR · Nepalese Rupee (रू)", "रू ", 2),
            Triple("QAR · Qatari Riyal (ر.ق)", "ر.ق ", 2),
            Triple("KWD · Kuwaiti Dinar (د.ك)", "د.ك ", 3),
            Triple("BHD · Bahraini Dinar (د.ب)", "د.ب ", 3),
            Triple("OMR · Omani Rial (ر.ع.)", "ر.ع. ", 3),
            Triple("SGD · Singapore Dollar (S$)", "S$", 2)
        )
        AlertDialog.Builder(this).setTitle("Choose currency").setItems(currencies.map { it.first }.toTypedArray()) { _, which ->
            val currency = currencies[which]
            val quote = 34.toChar().toString()
            val format = quote + currency.second + quote + "#,##0" + if (currency.third > 0) "." + "0".repeat(currency.third) else ""
            applyNumberFormatToTargets(format)
        }.showProfessional()
    }
    /** Display-only literals: never modify the underlying numeric value or formula. */
    private fun customNumberFormatDialog() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(4)) }
        val prefix = EditText(this).apply { hint = "Before number (e.g. ₹)"; setSingleLine(true) }
        val suffix = EditText(this).apply { hint = "After number (e.g. kg or %)"; setSingleLine(true) }
        val range = EditText(this).apply {
            hint = "Apply to range (e.g. A1:C10)"; setSingleLine(true)
            setText(selectedRangeLabel?.takeIf { selectedRangeCells.isNotEmpty() } ?: selected)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        panel.addView(prefix); panel.addView(suffix)
        panel.addView(TextView(this).apply { text = "Apply to range"; textSize = 13f; setPadding(0, dp(10), 0, dp(2)) })
        panel.addView(range, LinearLayout.LayoutParams(-1, -2))
        panel.addView(TextView(this).apply { text = "Display only • original value and formula remain unchanged"; textSize = 12f; setPadding(0, dp(8), 0, 0) })
        AlertDialog.Builder(this).setTitle("Custom number display").setView(panel)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply") { _, _ ->
                val before = prefix.text.toString(); val after = suffix.text.toString()
                val target = numberFormatTargets(range.text.toString()) ?: return@setPositiveButton
                val quote = 34.toChar().toString()
                fun quoted(value: String) = quote + value.replace(quote, quote + quote) + quote
                val format = if (before.isEmpty() && after.isEmpty()) "General" else
                    (if (before.isNotEmpty()) quoted(before) else "") + "#,##0.############" + (if (after.isNotEmpty()) quoted(after) else "")
                target.second.forEach { styleFor(it).numberFormat = format }
                refreshStyledCells(target.second)
                status.text = "Custom display format applied to ${target.first} · ${target.second.size} cells; values preserved"
            }.showProfessional()
    }
    private fun tableMenu() {
        val rangeInput = EditText(this).apply {
            hint = "Enter range, e.g. A1:D20"
            setSingleLine(true)
            setText(selectedRangeLabel?.takeIf { it.contains(":") } ?: run {
                val used = usedRange()
                "A1:${colName(used.second)}${used.first}"
            })
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(8))
            addView(TextView(this@MainActivity).apply {
                text = "Select the exact table range. Formatting applies to every cell in both the selected rows and columns."
                textSize = 13f
                setTextColor(themedCellTextColor(Color.rgb(24,32,39)))
                setPadding(0, 0, 0, dp(8))
            })
            addView(rangeInput, LinearLayout.LayoutParams(-1, -2))
        }
        val actions = listOf(
            "Format first row as heading",
            "Apply table style to full range",
            "Apply THICK borders to full range",
            "Remove table styling from range",
            "Clear first-row heading"
        )
        lateinit var dialog: android.app.AlertDialog
        actions.forEachIndexed { index, label ->
            val button = TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(themedCellTextColor(Color.rgb(24,32,39)))
                setPadding(dp(12), dp(13), dp(12), dp(13))
                isClickable = true
                isFocusable = true
                background = roundedToolbarBackground(themedSurface(Color.WHITE), themedColor(Color.rgb(204,218,209)), 8)
                setOnClickListener {
                    val range = rangeInput.text.toString().trim().uppercase(Locale.ROOT)
                    val cells = parseCellRange(range)
                    if (cells.isEmpty()) {
                        status.text = "Invalid range. Example: A1:D20"
                        rangeInput.error = "Use a valid range such as A1:D20"
                    } else {
                        dialog.dismiss()
                        if (index == 1) chooseNativeTableStyle(cells, range) else applyTableRangeAction(index, cells, range)
                    }
                }
            }
            panel.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        }
        dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Table and borders")
            .setView(panel)
            .setNegativeButton("Cancel", null)
            .create()
        dialog.show()
    }

    private fun chooseNativeTableStyle(cells: List<String>, range: String) {
        val styles = listOf(
            "Blue" to "#1F4E78", "Green" to "#217346", "Purple" to "#7030A0",
            "Orange" to "#C65911", "Teal" to "#0F6B78", "Gray" to "#595959",
            "Dark" to "#263746", "Light" to "#4472C4", "Ruby" to "#7F1D1D",
            "Gold" to "#806000", "Navy" to "#172554", "Cyan" to "#0891B2",
            "Rose" to "#BE123C", "Lime" to "#4D7C0F", "Indigo" to "#4338CA",
            "Coral" to "#E05D4F", "Mint" to "#0F766E", "Plum" to "#7E22CE",
            "Slate" to "#475569", "Bronze" to "#92400E"
        )
        AlertDialog.Builder(this).setTitle("Choose table colour")
            .setItems(styles.map { it.first }.toTypedArray()) { _, which ->
                applyTableRangeAction(1, cells, range, styles[which].second)
            }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun applyTableRangeAction(action: Int, cells: List<String>, range: String, tableHeaderHex: String? = null) {
        val affected = linkedSetOf<String>()
        val rows = cells.mapNotNull { Regex("[0-9]+").find(it)?.value?.toIntOrNull() }.distinct().sorted()
        val columns = cells.mapNotNull { Regex("^[A-Z]+").find(it)?.value }.distinct().sortedBy { columnIndex(it) }
        if (rows.isEmpty() || columns.isEmpty()) { status.text = "Invalid table range"; return }
        val headerRow = rows.first()
        when (action) {
            0 -> {
                tableHeaderRow = headerRow
                columns.forEachIndexed { index, col ->
                    val address = "${col}$headerRow"; affected.add(address)
                    styleFor(address).apply {
                        bold = true; fillColor = dayPalettes[dayPaletteIndex.coerceIn(dayPalettes.indices)].primary
                        textColor = themedColor(Color.WHITE); border = true
                    }
                }
                status.text = "Header applied to ${columns.first()}${headerRow}:${columns.last()}${headerRow}"
            }
            1 -> {
                val headerColor = Color.parseColor(tableHeaderHex ?: "#217346")
                fun tint(component: Int, amount: Float): Int = (component * (1f - amount) + 255f * amount).toInt().coerceIn(0, 255)
                val lightColor = Color.rgb(tint(Color.red(headerColor), 0.88f), tint(Color.green(headerColor), 0.88f), tint(Color.blue(headerColor), 0.88f))
                val lighterColor = Color.rgb(tint(Color.red(headerColor), 0.94f), tint(Color.green(headerColor), 0.94f), tint(Color.blue(headerColor), 0.94f))
                cells.forEach { address ->
                    affected.add(address)
                    val row = Regex("[0-9]+").find(address)?.value?.toIntOrNull() ?: headerRow
                    val col = Regex("^[A-Z]+").find(address)?.value ?: columns.first()
                    val st = styleFor(address)
                    // Table styles apply colour formatting only. Borders remain a separate command.
                    st.border = false
                    st.thickBorder = false
                    if (row == headerRow) {
                        st.bold = true
                        st.fillColor = headerColor
                        st.textColor = contrastAwareCellTextColor(Color.WHITE, headerColor)
                    } else {
                        val bandFill = if (darkMode) Color.rgb(18,26,43)
                            else if ((row - headerRow) % 2 == 0) lighterColor else lightColor
                        st.fillColor = bandFill
                        st.textColor = contrastAwareCellTextColor(Color.rgb(24, 32, 39), bandFill)
                    }
                }
                tableHeaderRow = headerRow
                status.text = "Table style applied to $range"
            }
            2 -> {
                cells.forEach { address ->
                    affected.add(address)
                    styleFor(address).apply { border = true; thickBorder = true }
                }
                status.text = "Thick row and column borders applied to $range"
            }
            3 -> {
                cells.forEach { address ->
                    affected.add(address)
                    sheetStyles[address]?.let { st ->
                        st.border = false; st.thickBorder = false; st.bold = false
                        st.fillColor = themedSurface(Color.WHITE)
                        st.textColor = themedCellTextColor(Color.rgb(24, 32, 39))
                        if (st == CellStyle()) sheetStyles.remove(address)
                    }
                }
                if (tableHeaderRow?.let { it in rows } == true) tableHeaderRow = null
                status.text = "Table styling removed from $range"
            }
            4 -> {
                columns.forEach { col ->
                    val address = "${col}$headerRow"; affected.add(address)
                    sheetStyles[address]?.let { st ->
                        st.bold = false; st.fillColor = themedSurface(Color.WHITE)
                        st.textColor = themedCellTextColor(Color.rgb(24, 32, 39))
                        st.border = false; st.thickBorder = false
                        if (st == CellStyle()) sheetStyles.remove(address)
                    }
                }
                if (tableHeaderRow == headerRow) tableHeaderRow = null
                status.text = "Heading cleared for $range"
            }
        }
        workbookRevision.incrementAndGet()
        refreshStyledCells(affected)
    }

    /** Returns the last used row and column (zero-based column), including formula cells. */
    private fun usedRange(): Pair<Int, Int> {
        var foundUsedCell = false
        var lastRow = 1
        var lastCol = 0
        val addressPattern = Regex("([A-Z]+)([0-9]+)", RegexOption.IGNORE_CASE)
        data.forEach { (address, value) ->
            if (value.isBlank()) return@forEach
            val match = addressPattern.matchEntire(address) ?: return@forEach
            foundUsedCell = true
            lastCol = max(lastCol, columnIndex(match.groupValues[1].uppercase(Locale.ROOT)))
            lastRow = max(lastRow, match.groupValues[2].toIntOrNull() ?: 1)
        }
        if (!foundUsedCell) {
            val match = addressPattern.matchEntire(selected)
            val row = match?.groupValues?.get(2)?.toIntOrNull() ?: 1
            val col = match?.groupValues?.get(1)?.uppercase(Locale.ROOT)?.let { columnIndex(it) } ?: 0
            return max(1, row) to col.coerceIn(0, colLimit - 1)
        }
        return lastRow.coerceAtLeast(1) to lastCol.coerceIn(0, colLimit - 1)
    }

    private fun columnIndex(column: String): Int {
        var result = 0
        column.forEach { result = result * 26 + (it.uppercaseChar() - 'A' + 1) }
        return (result - 1).coerceAtLeast(0)
    }

    private fun conditionalFormattingMenu() {
        val rangeInput = EditText(this).apply { hint = "Range e.g. A1:D20"; setSingleLine(true); setText(selectedRangeLabel ?: selected) }
        val options = arrayOf("Greater than", "Less than", "Equal to", "Text contains", "Duplicate values", "Blank cells")
        AlertDialog.Builder(this).setTitle("Conditional Formatting").setMessage("Highlight matching cells in the entered range.")
            .setItems(options) { _, which ->
                val rawRange = rangeInput.text.toString().trim().uppercase(Locale.ROOT)
                val range = if (Regex("^[A-Z]{1,3}[0-9]+$").matches(rawRange)) "$rawRange:$rawRange" else rawRange
                val cells = parseCellRange(rawRange)
                if (cells.isEmpty()) { status.text = "Enter a valid range such as A1:D20"; return@setItems }
                if (which >= 4) {
                    val rule = ConditionalFormatRule(type = if (which == 4) "duplicateValues" else "blanks", range = range)
                    applyConditionalRule(rule, cells)
                } else {
                    val valueInput = EditText(this).apply { hint = if (which == 3) "Text to find" else "Number"; setSingleLine(true) }
                    AlertDialog.Builder(this).setTitle(options[which]).setView(valueInput).setNegativeButton("Cancel", null)
                        .setPositiveButton("Apply") { _, _ ->
                            val value = valueInput.text.toString().trim()
                            if (value.isEmpty()) { status.text = "Enter a value"; return@setPositiveButton }
                            val type = if (which == 3) "textContains" else "cellValue"
                            val op = when (which) { 0 -> "greaterThan"; 1 -> "lessThan"; else -> "equal" }
                            applyConditionalRule(ConditionalFormatRule(type = type, range = range, operator = op, value = value, text = value), cells)
                        }.showProfessional()
                }
            }.setNegativeButton("Cancel", null).showProfessional().also { dialog ->
                dialog.setOnShowListener { dialog.setMessage("Range: " + rangeInput.text + "\nChoose a conditional formatting rule.") }
            }
    }

    private fun applyConditionalRule(rule: ConditionalFormatRule, cells: List<String>) {
        val error = ConditionalFormatting.validate(rule)
        if (error != null) { status.text = error; return }
        val values = cells.map { data[it] }
        val counts = ConditionalFormatting.duplicateCounts(values)
        var changed = 0
        cells.forEachIndexed { index, address ->
            val value = values[index]
            val key = value?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (ConditionalFormatting.matches(rule, value, counts[key] ?: 0)) {
                styleFor(address).apply { fillColor = 0xFFFFF2CC.toInt(); textColor = 0xFF7F6000.toInt() }
                changed++
            }
        }
        render()
        status.text = "Conditional formatting applied to " + changed + " cell(s)"
    }

    private fun dataValidationMenu() {
        val rangeInput = EditText(this).apply { hint = "Range e.g. A1:A20"; setSingleLine(true); setText(selectedRangeLabel ?: selected) }
        val choices = arrayOf("Whole numbers", "Decimal numbers", "Text only", "Allowed list")
        AlertDialog.Builder(this).setTitle("Data Validation").setView(rangeInput).setItems(choices) { _, which ->
            val cells = parseCellRange(rangeInput.text.toString())
            if (cells.isEmpty()) { status.text = "Enter a valid range"; return@setItems }
            if (which == 3) {
                val allowedInput = EditText(this).apply { hint = "Allowed values separated by commas"; setSingleLine(true) }
                AlertDialog.Builder(this).setTitle("Allowed values").setView(allowedInput).setNegativeButton("Cancel", null)
                    .setPositiveButton("Check") { _, _ ->
                        val allowed = allowedInput.text.toString().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                        val invalid = cells.filter { data[it].orEmpty().isNotBlank() && data[it].orEmpty() !in allowed }
                        status.text = if (invalid.isEmpty()) "Validation passed for " + cells.size + " cells" else "Invalid cells: " + invalid.take(6).joinToString()
                    }.showProfessional()
            } else {
                val invalid = cells.filter { address ->
                    val value = data[address].orEmpty().trim()
                    if (value.isEmpty() || value.startsWith("=")) false else when (which) {
                        0 -> value.toLongOrNull() == null
                        1 -> value.toDoubleOrNull() == null
                        else -> value.toDoubleOrNull() != null
                    }
                }
                status.text = if (invalid.isEmpty()) "Validation passed for " + cells.size + " cells" else "Invalid cells: " + invalid.take(6).joinToString()
            }
        }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun dataCleaningMenu() {
        val rangeInput = EditText(this).apply { hint = "Range e.g. A1:D50"; setSingleLine(true); setText(selectedRangeLabel ?: selected) }
        val choices = arrayOf("Trim spaces", "Remove duplicate rows", "Clear blank rows")
        AlertDialog.Builder(this).setTitle("Data Cleaning").setView(rangeInput).setItems(choices) { _, which ->
            val cells = parseCellRange(rangeInput.text.toString())
            if (cells.isEmpty()) { status.text = "Enter a valid range"; return@setItems }
            val rows = cells.mapNotNull { Regex("[0-9]+").find(it)?.value?.toIntOrNull() }.distinct().sorted()
            val columns = cells.mapNotNull { Regex("^[A-Z]+").find(it)?.value }.distinct().sortedBy { columnIndex(it) }
            when (which) {
                0 -> { var changed = 0; cells.forEach { a -> val old = data[a].orEmpty(); if (old != old.trim()) { data[a] = old.trim(); changed++ } }; workbookRevision.incrementAndGet(); render(); status.text = "Trimmed " + changed + " cell(s)" }
                1 -> {
                    if (rows.size < 2) { status.text = "Select a header and data rows"; return@setItems }
                    val seen = mutableSetOf<String>(); var removed = 0
                    rows.drop(1).forEach { row -> val key = columns.joinToString("\u001F") { col -> data[col + row].orEmpty().trim().lowercase(Locale.ROOT) }; if (key.isNotBlank() && !seen.add(key)) { columns.forEach { data.remove(it + row) }; removed++ } }
                    workbookRevision.incrementAndGet(); render(); status.text = "Removed " + removed + " duplicate row(s)"
                }
                else -> { var removed = 0; rows.drop(1).forEach { row -> val rowCells = columns.map { it + row }; if (rowCells.all { data[it].orEmpty().isBlank() }) { rowCells.forEach { data.remove(it) }; removed++ } }; workbookRevision.incrementAndGet(); render(); status.text = "Cleared " + removed + " blank row(s)" }
            }
        }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun clearFilters() {
        filterColumn = null
        filterText = null
        filterCriteria.clear()
        for (i in 0 until grid.childCount) {
            val rowView = grid.getChildAt(i) as? LinearLayout ?: continue
            rowView.visibility = android.view.View.VISIBLE
        }
        refreshFilterVisibility()
        status.text = "Filters cleared"
    }

    private fun filterByCellColour() {
        val fill = sheetStyles[selected]?.fillColor ?: run { status.text = "Select a filled cell first"; return }
        val header = tableHeaderRow ?: 1
        val matching = (header + 1..rowCount).filter { row -> (0 until colLimit).any { c -> sheetStyles[colName(c) + row]?.fillColor == fill } }.toSet()
        for (i in 0 until grid.childCount) { val rowView = grid.getChildAt(i) as? LinearLayout ?: continue; val row = rowView.tag as? Int ?: (i + 2); rowView.visibility = if (row <= header || row in matching) android.view.View.VISIBLE else android.view.View.GONE }
        status.text = "Colour filter: " + matching.size + " matching row(s)"
    }

    private fun pivotSummaryMenu(dashboard: Boolean) {
        val rangeInput = EditText(this).apply { hint = "Data range e.g. A1:D100"; setSingleLine(true); setText(selectedRangeLabel ?: selected) }
        AlertDialog.Builder(this).setTitle(if (dashboard) "Dashboard Builder" else "Pivot Summary").setView(rangeInput)
            .setMessage("Groups the first column and counts its values, then creates a new summary sheet.")
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val cells = parseCellRange(rangeInput.text.toString())
                if (cells.isEmpty()) { status.text = "Enter a valid data range"; return@setPositiveButton }
                val rows = cells.mapNotNull { Regex("[0-9]+").find(it)?.value?.toIntOrNull() }.distinct().sorted()
                val columns = cells.mapNotNull { Regex("^[A-Z]+").find(it)?.value }.distinct().sortedBy { columnIndex(it) }
                if (rows.size < 2 || columns.isEmpty()) { status.text = "Range needs a header and data rows"; return@setPositiveButton }
                val first = columns.first(); val title = data[first + rows.first()].orEmpty().ifBlank { "Category" }
                val counts = linkedMapOf<String, Int>()
                rows.drop(1).forEach { row -> val value = data[first + row].orEmpty().ifBlank { "(Blank)" }; counts[value] = (counts[value] ?: 0) + 1 }
                addSheet()
                data["A1"] = (if (dashboard) "Dashboard • " else "Pivot Summary • ") + title
                data["A2"] = "Category"; data["B2"] = "Count"
                counts.entries.sortedByDescending { it.value }.forEachIndexed { index, entry -> data["A" + (index + 3)] = entry.key; data["B" + (index + 3)] = entry.value.toString() }
                styleFor("A1").apply { bold = true; fillColor = 0xFF155E3B.toInt(); textColor = Color.WHITE }
                listOf("A2", "B2").forEach { a -> styleFor(a).apply { bold = true; fillColor = 0xFF1B7652.toInt(); textColor = Color.WHITE; border = true } }
                workbookRevision.incrementAndGet(); render(); status.text = (if (dashboard) "Dashboard" else "Pivot summary") + " created on " + sheetName
            }.showProfessional()
    }
    private fun filterMenu() {
        val choices = arrayOf("All Columns — tap any heading to filter", "Specific Column — choose one column")
        AlertDialog.Builder(this).setTitle("Choose filter scope")
            .setItems(choices) { _, which ->
                if (which == 0) {
                    filterAllColumns = true
                    // Rebind the currently visible header cells immediately. This also
                    // covers the case where filter mode is enabled after the sheet grid
                    // was first rendered and avoids depending on a later full render.
                    for (column in 0 until minOf(colLimit, columnHeader.childCount - 1)) {
                        val headerCell = columnHeader.getChildAt(column + 1)
                        headerCell.isClickable = true
                        headerCell.isFocusable = true
                        headerCell.setOnClickListener { showColumnFilterDialog(colName(column)) }
                    }
                    // Bind the visible worksheet heading cells (row 1) as well as
                    // the A/B/C column-letter strip. Users commonly tap the actual
                    // table headings to open each column's filter input.
                    for (column in 0 until minOf(colLimit, frozenFirstRow.childCount - 1)) {
                        val headingCell = frozenFirstRow.getChildAt(column + 1)
                        headingCell.isClickable = true
                        headingCell.setOnClickListener { showColumnFilterDialog(colName(column)) }
                    }
                    columnHeader.invalidate()
                    frozenFirstRow.invalidate()
                    headerHorizontal.invalidate()
                    status.text = "All Columns filter mode enabled · tap a heading or column letter"
                } else {
                    filterAllColumns = false
                    val current = Regex("^([A-Z]+)[0-9]+$").matchEntire(selected)?.groupValues?.get(1) ?: "A"
                    showColumnFilterDialog(current)
                }
            }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun showColumnFilterDialog(columnName: String) {
        val col = columnName.uppercase(Locale.ROOT)
        val current = filterCriteria[col].orEmpty().split(":", limit = 2)
        val currentMode = current.getOrNull(0)?.takeIf { it in listOf("equal", "starts-with", "not-equal", "blank") } ?: "equal"
        val currentValue = current.getOrElse(1) { "" }
        val choices = arrayOf("Equal", "Starts with", "Not equal", "Blank")
        AlertDialog.Builder(this).setTitle("Filter column $col")
            .setItems(choices) { _, which ->
                val mode = when (which) { 0 -> "equal"; 1 -> "starts-with"; 2 -> "not-equal"; else -> "blank" }
                if (mode == "blank") {
                    filterCriteria[col] = "blank:"
                    filterColumn = filterCriteria.keys.lastOrNull()
                    filterText = filterColumn?.let { filterCriteria[it] }
                    refreshFilterVisibility()
                } else {
                    val queryInput = EditText(this).apply {
                        hint = when (mode) { "equal" -> "Exact value to match"; "starts-with" -> "Beginning of value (e.g. 47)"; else -> "Value to exclude" }
                        setSingleLine(true)
                        setText(if (currentMode == mode) currentValue else "")
                    }
                    AlertDialog.Builder(this).setTitle(when (mode) { "equal" -> "Equal to…"; "starts-with" -> "Starts with…"; else -> "Not equal to…" })
                        .setView(queryInput)
                        .setPositiveButton("Apply") { _, _ ->
                            val q = queryInput.text.toString().trim()
                            if (q.isEmpty()) filterCriteria.remove(col) else filterCriteria[col] = mode + ":" + q
                            filterColumn = filterCriteria.keys.lastOrNull()
                            filterText = filterColumn?.let { filterCriteria[it] }
                            refreshFilterVisibility()
                        }.setNegativeButton("Cancel", null).showProfessional()
                }
            }.setNeutralButton("Clear this column") { _, _ ->
                filterCriteria.remove(col)
                filterColumn = filterCriteria.keys.lastOrNull()
                filterText = filterColumn?.let { filterCriteria[it] }
                refreshFilterVisibility()
            }.setNegativeButton("Cancel", null).showProfessional()
    }

    private fun sortColumn() {
        val col = selected.takeWhile { it.isLetter() }
        val sortColumnIndex = columnIndex(col)
        val headerRow = tableHeaderRow ?: 1
        val jobId = sortJobId.incrementAndGet()
        // A sort changes row-to-value mapping; any in-flight filter snapshot must be discarded.
        filterJobId.incrementAndGet()
        val capturedSheet = sheetName
        val capturedRowCount = rowCount
        val capturedRevision = workbookRevision.get()
        // Snapshot values and styles together on main. A row containing only formatting
        // is still a real row for sort/cleanup purposes and must not leave stale styles behind.
        val allRowsSnapshot = (headerRow + 1..capturedRowCount).map { row ->
            row to (0 until colLimit).map { c -> data["${colName(c)}$row"].orEmpty() }
        }
        val styleSnapshot = allRowsSnapshot.associate { (oldRow, _) ->
            oldRow to (0 until colLimit).mapNotNull { c ->
                sheetStyles["${colName(c)}$oldRow"]?.let { c to it.copy() }
            }.toMap()
        }
        val rowSnapshot = allRowsSnapshot.filter { (row, values) ->
            values.any { it.isNotEmpty() } || styleSnapshot[row].orEmpty().isNotEmpty()
        }
        status.text = "Sorting rows in background…"
        try {
            backgroundExecutor.execute {
                try {
                    val sorted = rowSnapshot.sortedWith(
                        compareBy<Pair<Int, List<String>>> { it.second.all { value -> value.isEmpty() } }
                            .thenBy {
                                val value = it.second.getOrNull(sortColumnIndex).orEmpty()
                                value.toDoubleOrNull()?.let { number -> String.format(Locale.US, "%030.8f", number) }
                                    ?: value.lowercase(Locale.US)
                            }
                    )
                    mainHandler.post {
                        if (isFinishing || isDestroyed || jobId != sortJobId.get() ||
                            sheetName != capturedSheet || rowCount != capturedRowCount ||
                            workbookRevision.get() != capturedRevision ||
                            (tableHeaderRow ?: 1) != headerRow) {
                            if (!isFinishing && !isDestroyed && jobId == sortJobId.get() && sheetName == capturedSheet) {
                                status.text = "Sort cancelled: workbook changed. Please retry."
                            }
                            return@post
                        }

                        // Optimistic concurrency check: if any source row changed while sorting,
                        // discard the result instead of overwriting newer edits/styles.
                        val valuesStillMatch = allRowsSnapshot.all { (row, values) ->
                            values.indices.all { c -> data["${colName(c)}$row"].orEmpty() == values[c] }
                        }
                        val stylesStillMatch = styleSnapshot.all { (row, snapshot) ->
                            (0 until colLimit).all { c -> sheetStyles["${colName(c)}$row"] == snapshot[c] }
                        }
                        if (!valuesStillMatch || !stylesStillMatch) {
                            status.text = "Sort cancelled: cells changed during sorting. Please retry."
                            return@post
                        }

                        // Sorting changes row-to-value mapping. Invalidate filter jobs that may
                        // have started while this sort was being calculated, before committing.
                        filterJobId.incrementAndGet()
                        // Commit as one main-thread operation only after every stale-result guard passes.
                        // Clear the entire sortable region, not just non-empty rows. This
                        // removes stale formatting from blank rows and prevents ghost styles.
                        for (oldRow in (headerRow + 1)..capturedRowCount) {
                            for (c in 0 until colLimit) {
                                val address = "${colName(c)}$oldRow"
                                data.remove(address)
                                sheetStyles.remove(address)
                            }
                        }
                        sorted.forEachIndexed { index, pair ->
                            val newRow = headerRow + 1 + index
                            pair.second.forEachIndexed { c, value ->
                                if (value.isNotEmpty()) data["${colName(c)}$newRow"] = value
                            }
                            styleSnapshot[pair.first].orEmpty().forEach { (c, style) ->
                                sheetStyles["${colName(c)}$newRow"] = style.copy()
                            }
                        }
                        formulaDisplayCache.clear()
                        render()
                        status.text = "Sorted complete rows by $col; related row data kept together"
                    }
                } catch (error: Exception) {
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed && jobId == sortJobId.get() && sheetName == capturedSheet) {
                            status.text = "Sort failed safely: ${error.message ?: "please retry"}"
                        }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            if (!isFinishing && !isDestroyed) status.text = "Sort cancelled; please retry"
        }
    }

    override fun onDestroy() {
        // Invalidate pending UI callbacks and stop background work when this Activity is gone.
        inlineEditGeneration++
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            backInvokedCallback?.let { callback ->
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
            }
        }
        backInvokedCallback = null
        filterJobId.incrementAndGet()
        sortJobId.incrementAndGet()
        formulaRecalcJobId.incrementAndGet()
        backgroundExecutor.shutdownNow()
        super.onDestroy()
    }
    /**
     * Grid rendering must not evaluate formulas synchronously on Android's UI thread.
     * Formula values are populated by scheduleFormulaRecalculation(); until then a
     * lightweight placeholder is shown. Literal values remain immediately visible.
     */
    private fun displayForGrid(address: String): String {
        val raw = data[address]
        if (raw.isNullOrEmpty()) {
            formulaSpillCache["$sheetName!$address"]?.let { return it }
        }
        if (raw == null) return ""
        val st = sheetStyles[address]
        if (!raw.trimStart().startsWith("=")) {
            val number = raw.toDoubleOrNull()
            return if (number != null && st != null) formatNumber(number, st.numberFormat, raw) else raw
        }
        val cacheKey = "$sheetName|$address|$raw|${st?.numberFormat ?: "General"}"
        return formulaDisplayCache[cacheKey] ?: "…"
    }

    private fun display(address:String):String {
        val raw = data[address] ?: return ""
        val st = sheetStyles[address]
        if (!raw.startsWith("=")) {
            val number = raw.toDoubleOrNull()
            return if (number != null && st != null) formatNumber(number, st.numberFormat, raw) else raw
        }
        val cacheKey = "$sheetName|$address|$raw|${st?.numberFormat ?: "General"}"
        // Formula cells are evaluated only by HyperFormula's isolated runtime.
        // Never synchronously invoke POI or the legacy local FormulaEngine here.
        return formulaDisplayCache[cacheKey] ?: "…"
    }
    private fun formatNumber(value: Double, format: String, fallback: String): String {
        when (format) {
            "Number (2 decimals)" -> return String.format(Locale.US, "%.2f", value)
            "Percentage" -> return String.format(Locale.US, "%.2f%%", value * 100.0)
            "Currency" -> return String.format(Locale.US, "$%.2f", value)
            "Date (text display)", "Date" -> return java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(((value - 25569.0) * 86400000.0).toLong()))
            "Time" -> return java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date(((value - Math.floor(value)) * 86400000.0).toLong()))
            "Date & Time" -> return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(java.util.Date(((value - 25569.0) * 86400000.0).toLong()))
            "Scientific" -> return String.format(Locale.US, "%.2E", value)
        }
        if (format == "General" || format.isBlank() || format == "Text") return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.4f", value)
        var pattern = format; var prefix = ""; var suffix = ""
        if (pattern.startsWith("\"")) {
            val end = pattern.indexOf("\"", 1)
            if (end > 0) { prefix = pattern.substring(1, end).replace("\"\"", "\""); pattern = pattern.substring(end + 1) }
        }
        if (pattern.endsWith("\"")) {
            val start = pattern.lastIndexOf("\"", pattern.lastIndex - 1)
            if (start >= 0) { suffix = pattern.substring(start + 1, pattern.lastIndex).replace("\"\"", "\""); pattern = pattern.substring(0, start) }
        }
        if (prefix.isEmpty() && suffix.isEmpty()) return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.4f", value)
        val decimals = pattern.substringAfter(".", "").takeWhile { it == '0' || it == '#' || it == '?' }
        val maxDecimals = decimals.length.coerceIn(0, 12)
        val minDecimals = decimals.count { it == '0' }.coerceIn(0, maxDecimals)
        val number = java.text.NumberFormat.getNumberInstance(Locale.US).apply {
            isGroupingUsed = pattern.substringBefore(".").contains(",")
            minimumFractionDigits = minDecimals; maximumFractionDigits = maxDecimals
        }.format(kotlin.math.abs(value))
        return (if (value < 0) "-" else "") + prefix + number + suffix
    }
    private fun colName(index:Int):String {
        var n=index+1; var out=""
        while(n>0) { val r=(n-1)%26; out=('A'.code+r).toChar()+out; n=(n-1)/26 }
        return out
    }

    /** Expand the shared worksheet viewport without changing existing cell addresses or values. */
    private fun ensureColumnCapacity(requiredColumns: Int) {
        require(requiredColumns in 1..maxSupportedColumns) {
            "Workbook needs $requiredColumns columns; Nice Excel supports up to $maxSupportedColumns."
        }
        if (requiredColumns <= colLimit) return
        colLimit = requiredColumns
        columnWidthsBySheet.keys.toList().forEach { name ->
            val old = columnWidthsBySheet[name].orEmpty()
            columnWidthsBySheet[name] = List(colLimit) { index ->
                old.getOrNull(index) ?: autoFitWidth(colName(index).length)
            }
        }
        lastColumnWidths = List(colLimit) { index ->
            lastColumnWidths.getOrNull(index) ?: autoFitWidth(colName(index).length)
        }
        Log.i("NiceExcel", "COLUMN_CAPACITY_EXPANDED columns=$colLimit")
    }

    /** Add one blank column after the current rightmost worksheet column. */
    private fun addColumnAtRight() {
        if (colLimit >= maxSupportedColumns) {
            Toast.makeText(this, "Column limit reached ($maxSupportedColumns)", Toast.LENGTH_LONG).show()
            return
        }
        ensureColumnCapacity(colLimit + 1)
        render()
        status.text = "Added column ${colName(colLimit - 1)}"
        Toast.makeText(this, "Added column ${colName(colLimit - 1)}", Toast.LENGTH_SHORT).show()
    }

    private fun requiredColumnsForWorkbook(
        cellSheets: Map<String, Map<String, String>>,
        styleSheets: Map<String, Map<String, CellStyle>> = emptyMap(),
        merges: Map<String, out List<String>> = emptyMap()
    ): Int {
        var required = 26
        val pattern = Regex("^([A-Z]+)[0-9]+$", RegexOption.IGNORE_CASE)
        (cellSheets.values + styleSheets.values).forEach { cells ->
            cells.keys.forEach cellLoop@{ address ->
                val match = pattern.matchEntire(address) ?: return@cellLoop
                required = max(required, columnIndex(match.groupValues[1]) + 1)
            }
        }
        merges.values.flatten().forEach { range ->
            range.split(":").forEach mergeLoop@{ address ->
                val match = pattern.matchEntire(address) ?: return@mergeLoop
                required = max(required, columnIndex(match.groupValues[1]) + 1)
            }
        }
        if (required > maxSupportedColumns) {
            throw IllegalArgumentException("File contains $required columns; maximum supported is $maxSupportedColumns.")
        }
        return required
    }

    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()

    /** Reset the three synchronized worksheet strips after loading a new workbook.
     * The selected address is reset to A1, so retaining an old horizontal offset can
     * show Q:Z while the name box says A1/C1 and looks like phantom extra columns.
     */
    private fun resetWorksheetHorizontalScroll() {
        if (!::headerHorizontal.isInitialized || !::frozenRowHorizontal.isInitialized || !::bodyHorizontal.isInitialized) return
        headerHorizontal.post {
            headerHorizontal.scrollTo(0, 0)
            frozenRowHorizontal.scrollTo(0, 0)
            bodyHorizontal.scrollTo(0, 0)
        }
    }

    private fun openMenu() {
        AlertDialog.Builder(this).setTitle("Open workbook")
            .setItems(arrayOf("Excel workbook (.xlsx)", "CSV file (.csv)")) { _, which ->
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    // CSV providers may label files as text/csv, application/csv or octet-stream.
                    type = if (which == 0) "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" else "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, if (which == 0) arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream", "application/zip") else arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain", "application/octet-stream"))
                }
                startActivityForResult(i, if (which == 0) 14 else 12)
            }.setNegativeButton("Cancel", null).showProfessional()
    }
    private fun saveMenu() {
        AlertDialog.Builder(this).setTitle("Save workbook")
            .setItems(arrayOf("Excel workbook (.xlsx)", "CSV file (.csv)")) { _, which ->
                val xlsx = which == 0
                if (!xlsx) pendingCsv = buildCsvContent()
                val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = if (xlsx) "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" else "text/csv"
                    putExtra(Intent.EXTRA_TITLE, if (xlsx) "NiceExcel.xlsx" else "$sheetName.csv")
                }
                startActivityForResult(i, if (xlsx) 13 else 11)
            }.setNegativeButton("Cancel", null).showProfessional()
    }
    /**
     * Save a stable workbook snapshot off the UI thread. The OOXML writer preserves
     * formula expressions; calculated display values are maintained by HyperFormula.
     */
    private fun saveXlsxWithCalc(uri: android.net.Uri) {
        val sheetSnapshot = sheets.mapValues { (_, cells) -> cells.toMap() }
        val styleSnapshot = styles.mapValues { (_, cellStyles) ->
            cellStyles.mapValues { (_, style) -> style.copy() }
        }
        val mergeSnapshot = mergedRangesBySheet.mapValues { (_, ranges) -> ranges.toList() }
        val metadataSnapshot = metadataForSave()

        try {
            backgroundExecutor.execute {
                val sourceFile = java.io.File.createTempFile("niceexcel-save-", ".xlsx", cacheDir)
                try {
                    java.io.FileOutputStream(sourceFile).use { output ->
                        XlsxCodec.write(output, sheetSnapshot, styleSnapshot, metadataSnapshot, mergeSnapshot)
                    }
                    val destination = contentResolver.openOutputStream(uri)
                        ?: error("Could not open the selected save destination")
                    destination.use { output ->
                        sourceFile.inputStream().use { input -> input.copyTo(output) }
                    }
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed) {
                            status.text = "Excel workbook saved • formulas preserved"
                        }
                    }
                } catch (error: Exception) {
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed) {
                            status.text = "Save failed: ${error.message ?: "unknown error"}"
                        }
                    }
                } finally {
                    sourceFile.delete()
                }
            }
        } catch (error: RejectedExecutionException) {
            status.text = "Save unavailable: background worker is closing"
        }
    }


    private data class PdfExportOptions(
        val paper: String = "A4",
        val orientation: String = "Landscape",
        val scaling: String = "Fit all columns",
        val margins: String = "Normal",
        val allSheets: Boolean = true,
        val gridlines: Boolean = true,
        val repeatHeadings: Boolean = true,
        val showSheetName: Boolean = true
    )
    private var pendingPdfOptions = PdfExportOptions()

    private fun savePdfMenu() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        fun addChoice(label: String, values: Array<String>, selectedIndex: Int = 0): Spinner {
            panel.addView(TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(themedColor(Color.rgb(75, 90, 105)))
                setPadding(0, dp(8), 0, dp(3))
            })
            return Spinner(this).also { spinner ->
                spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, values)
                spinner.setSelection(selectedIndex)
                panel.addView(spinner)
            }
        }
        val sheetsChoice = addChoice("Worksheets", arrayOf("All worksheets", "Current worksheet only"))
        val paperChoice = addChoice("Paper size", arrayOf("A4", "A3", "Letter", "Legal"))
        val orientationChoice = addChoice("Orientation", arrayOf("Landscape", "Portrait"))
        val scaleChoice = addChoice("Content adjustment", arrayOf("Fit all columns", "Fit entire sheet on one page", "Actual size (multiple pages)"))
        val marginChoice = addChoice("Page margins", arrayOf("Normal", "Narrow", "Wide"))
        val gridCheck = CheckBox(this).apply { text = "Show cell gridlines"; isChecked = true }
        val headingCheck = CheckBox(this).apply { text = "Repeat worksheet header row"; isChecked = true }
        val sheetNameCheck = CheckBox(this).apply { text = "Show worksheet name"; isChecked = true }
        panel.addView(gridCheck)
        panel.addView(headingCheck)
        panel.addView(sheetNameCheck)
        AlertDialog.Builder(this)
            .setTitle("Export Excel to PDF")
            .setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                pendingPdfOptions = PdfExportOptions(
                    paper = paperChoice.selectedItem.toString(),
                    orientation = orientationChoice.selectedItem.toString(),
                    scaling = scaleChoice.selectedItem.toString(),
                    margins = marginChoice.selectedItem.toString(),
                    allSheets = sheetsChoice.selectedItemPosition == 0,
                    gridlines = gridCheck.isChecked,
                    repeatHeadings = headingCheck.isChecked,
                    showSheetName = sheetNameCheck.isChecked
                )
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_TITLE, "NiceExcel.pdf")
                }
                startActivityForResult(intent, 15)
            }
            .showProfessional()
    }

    private fun saveWorkbookPdf(uri: android.net.Uri, options: PdfExportOptions) {
        val cellSnapshot = if (options.allSheets) sheets.mapValues { it.value.toMap() }
            else linkedMapOf(sheetName to (sheets[sheetName]?.toMap() ?: emptyMap()))
        val styleSnapshot = if (options.allSheets) styles.mapValues { (_, map) -> map.mapValues { it.value.copy() } }
            else linkedMapOf(sheetName to (styles[sheetName]?.mapValues { it.value.copy() } ?: emptyMap()))
        val formulaSnapshot = formulaDisplayCache.toMap()
        val widthSnapshot = columnWidthsBySheet.mapValues { it.value.toList() }
        try {
            backgroundExecutor.execute {
                var document: PdfDocument? = null
                try {
                    document = PdfDocument()
                    val base = when (options.paper) {
                        "A3" -> 842 to 1191
                        "Letter" -> 612 to 792
                        "Legal" -> 612 to 1008
                        else -> 595 to 842
                    }
                    val pageW = if (options.orientation == "Landscape") maxOf(base.first, base.second) else minOf(base.first, base.second)
                    val pageH = if (options.orientation == "Landscape") minOf(base.first, base.second) else maxOf(base.first, base.second)
                    val margin = when (options.margins) { "Narrow" -> 18f; "Wide" -> 54f; else -> 30f }
                    val contentW = pageW - margin * 2f
                    val contentH = pageH - margin * 2f
                    var pageNumber = 0
                    cellSnapshot.forEach { (name, cells) ->
                        val stMap = styleSnapshot[name].orEmpty()
                        fun colNumber(label: String): Int {
                            var n = 0
                            label.forEach { ch -> if (ch in 'A'..'Z') n = n * 26 + (ch - 'A' + 1) }
                            return n
                        }
                        var maxRow = 1
                        var maxCol = 1
                        var hasPrintableContent = false
                        // Determine the printable area from actual cell contents, not
                        // style-only cells. Imported workbooks often carry formatting across
                        // hundreds of otherwise empty cells; counting those styles creates
                        // several blank PDF pages after the real data.
                        cells.forEach cellLoop@ { (address, rawValue) ->
                            if (rawValue.isBlank()) return@cellLoop
                            val normalizedAddress = address.uppercase(Locale.US)
                            val match = Regex("^([A-Z]+)([0-9]+)$").matchEntire(normalizedAddress) ?: return@cellLoop
                            // A formula whose last calculated display value is empty is
                            // visually blank; it must not extend the PDF print area to the
                            // right or create extra trailing pages.
                            if (rawValue.trimStart().startsWith("=")) {
                                val cellStyle = stMap[address]
                                val cacheKey = "$name|$address|$rawValue|${cellStyle?.numberFormat ?: "General"}"
                                val calculated = formulaSnapshot[cacheKey]
                                if (calculated != null && calculated.isBlank()) return@cellLoop
                            }
                            hasPrintableContent = true
                            maxCol = maxOf(maxCol, colNumber(match.groupValues[1]))
                            maxRow = maxOf(maxRow, match.groupValues[2].toIntOrNull() ?: 1)
                        }
                        // Do not create a blank PDF page for an empty worksheet. This also
                        // prevents empty trailing tabs from adding pages after the real data.
                        if (!hasPrintableContent) return@forEach
                        maxRow = maxRow.coerceAtMost(10000)
                        maxCol = maxCol.coerceIn(1, colLimit)
                        val widths = (1..maxCol).map { c ->
                            (widthSnapshot[name]?.getOrNull(c - 1)?.toFloat() ?: 82f).coerceIn(42f, 180f)
                        }
                        val totalW = widths.sum()
                        val rowH = 22f
                        val titleH = if (options.showSheetName) 22f else 0f
                        // Fit-all-columns must use the full printable page width.
                        // Do not cap this scale at 1x: narrower worksheets should expand
                        // to the right edge instead of leaving a large empty strip.
                        val widthScale = (contentW / totalW).coerceAtLeast(0.01f)
                        val sheetScale = minOf(widthScale, contentH / (titleH + maxRow * rowH))
                        val fitSinglePage = options.scaling == "Fit entire sheet on one page" && maxRow <= 120
                        val scale = when {
                            options.scaling == "Actual size (multiple pages)" -> 1f
                            fitSinglePage -> sheetScale.coerceAtLeast(0.01f)
                            else -> widthScale
                        }
                        val colChunks: List<IntRange> = if (options.scaling == "Actual size (multiple pages)") {
                            val chunks = mutableListOf<IntRange>()
                            var start = 1
                            while (start <= maxCol) {
                                var end = start
                                var used = 0f
                                while (end <= maxCol && (used + widths[end - 1]) <= contentW) {
                                    used += widths[end - 1]; end++
                                }
                                if (end == start) end++
                                chunks.add(start until end)
                                start = end
                            }
                            chunks
                        } else listOf(1..maxCol)
                        // Reserve an extra line for the repeated worksheet heading row.
                        val rowsPerPage = if (fitSinglePage) maxRow
                            else (((contentH - titleH) / (rowH * scale)).toInt() - if (options.repeatHeadings) 1 else 0).coerceAtLeast(1)
                        for (cols in colChunks) {
                            var firstRow = 1
                            while (firstRow <= maxRow) {
                                val lastRow = minOf(maxRow, firstRow + rowsPerPage - 1)
                                pageNumber++
                                val page = document!!.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                                val canvas = page.canvas
                                // Give the entire PDF page a solid white background so
                                // unused space never appears black in PDF viewers.
                                canvas.drawColor(Color.WHITE)
                                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                                paint.color = Color.BLACK
                                paint.textSize = 10f
                                paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                                val xStart = margin
                                if (options.showSheetName) canvas.drawText(name, margin, margin + 10f, paint)
                                var y = margin + titleH
                                // Repeat the actual worksheet heading row (usually row 1)
                                // on every continuation page, not just the A/B/C column labels.
                                if (firstRow > 1 && options.repeatHeadings) {
                                    var hx = xStart
                                    cols.forEach { c ->
                                        val address = colName(c - 1) + 1
                                        val raw = cells[address].orEmpty()
                                        val style = stMap[address]
                                        val key = name + "|" + address + "|" + raw + "|" + (style?.numberFormat ?: "General")
                                        val value = if (raw.trimStart().startsWith("=")) formulaSnapshot[key] ?: raw else {
                                            val number = raw.toDoubleOrNull()
                                            if (number != null && style != null) formatNumber(number, style.numberFormat, raw) else raw
                                        }
                                        val w = widths[c - 1] * scale
                                        paint.color = style?.fillColor ?: Color.rgb(232, 238, 245)
                                        canvas.drawRect(hx, y, hx + w, y + rowH * scale, paint)
                                        canvas.save()
                                        canvas.clipRect(hx + 2f, y + 1f, hx + w - 2f, y + rowH * scale - 1f)
                                        paint.color = style?.textColor ?: Color.DKGRAY
                                        val typefaceStyle = (if (style?.bold == true) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL) or
                                            (if (style?.italic == true) android.graphics.Typeface.ITALIC else 0)
                                        paint.typeface = android.graphics.Typeface.create("sans-serif", typefaceStyle)
                                        paint.textSize = ((style?.fontSize ?: 9f) * scale).coerceIn(1.5f, 12f)
                                        canvas.drawText(value.replace("\n", " "), hx + 4f * scale, y + rowH * scale * 0.68f, paint)
                                        canvas.restore()
                                        if (options.gridlines || style?.border == true || style?.thickBorder == true) {
                                            paint.color = if (style?.thickBorder == true) Color.DKGRAY else Color.LTGRAY
                                            paint.style = Paint.Style.STROKE
                                            paint.strokeWidth = if (style?.thickBorder == true) 1.5f else 0.45f
                                            canvas.drawRect(hx, y, hx + w, y + rowH * scale, paint)
                                            paint.style = Paint.Style.FILL
                                        }
                                        hx += w
                                    }
                                    y += rowH * scale
                                }
                                for (r in firstRow..lastRow) {
                                    var x = xStart
                                    cols.forEach { c ->
                                        val address = colName(c - 1) + r
                                        val raw = cells[address].orEmpty()
                                        val style = stMap[address]
                                        val formulaKey = "$name|$address|$raw|${style?.numberFormat ?: "General"}"
                                        val value = if (raw.trimStart().startsWith("=")) formulaSnapshot[formulaKey] ?: raw else {
                                            val number = raw.toDoubleOrNull()
                                            if (number != null && style != null) formatNumber(number, style.numberFormat, raw) else raw
                                        }
                                        val w = widths[c - 1] * scale
                                        paint.color = style?.fillColor ?: Color.WHITE
                                        canvas.drawRect(x, y, x + w, y + rowH * scale, paint)
                                        canvas.save()
                                        canvas.clipRect(x + 2f, y + 1f, x + w - 2f, y + rowH * scale - 1f)
                                        paint.color = style?.textColor ?: Color.BLACK
                                        val typefaceStyle = (if (style?.bold == true) android.graphics.Typeface.BOLD else 0) or
                                            (if (style?.italic == true) android.graphics.Typeface.ITALIC else 0)
                                        paint.typeface = android.graphics.Typeface.create("sans-serif", typefaceStyle)
                                        paint.textSize = ((style?.fontSize ?: 9f) * scale).coerceIn(1.5f, 12f)
                                        val text = value.replace("\n", " ")
                                        val textWidth = paint.measureText(text)
                                        val align = style?.alignment ?: Gravity.START
                                        val tx = when {
                                            (align and Gravity.CENTER_HORIZONTAL) == Gravity.CENTER_HORIZONTAL -> x + (w - textWidth) / 2f
                                            (align and Gravity.RIGHT) == Gravity.RIGHT -> x + w - textWidth - 4f
                                            else -> x + 4f * scale
                                        }
                                        canvas.drawText(text, tx, y + rowH * scale * 0.68f, paint)
                                        canvas.restore()
                                        if (options.gridlines || style?.border == true || style?.thickBorder == true) {
                                            paint.color = if (style?.thickBorder == true) Color.DKGRAY else Color.LTGRAY
                                            paint.style = Paint.Style.STROKE
                                            paint.strokeWidth = if (style?.thickBorder == true) 1.5f else 0.45f
                                            canvas.drawRect(x, y, x + w, y + rowH * scale, paint)
                                            paint.style = Paint.Style.FILL
                                        }
                                        x += w
                                    }
                                    y += rowH * scale
                                }
                                document!!.finishPage(page)
                                if (fitSinglePage) break
                                firstRow = lastRow + 1
                            }
                        }
                    }
                    val output = contentResolver.openOutputStream(uri) ?: error("Could not open PDF destination")
                    output.use { document!!.writeTo(it) }
                    mainHandler.post { if (!isFinishing && !isDestroyed) status.text = "PDF exported successfully • $pageNumber page(s)" }
                } catch (error: Exception) {
                    mainHandler.post { if (!isFinishing && !isDestroyed) status.text = "PDF export failed: ${error.message ?: "unknown error"}" }
                } finally {
                    document?.close()
                }
            }
        } catch (error: RejectedExecutionException) {
            status.text = "PDF export unavailable: background worker is closing"
        }
    }

    private fun buildCsvContent(): String {
        // Snapshot the active worksheet before the Android save picker opens.
        return (1..rowCount).joinToString("\r\n") { r ->
            (0 until colLimit).joinToString(",") { col ->
                val raw = data["${colName(col)}$r"].orEmpty()
                val escaped = raw.replace("\"", "\"\"")
                if (raw.contains(",") || raw.contains("\"") || raw.contains("\n") || raw.contains("\r")) "\"$escaped\"" else escaped
            }
        }
    }

    private fun saveCsv() {
        pendingCsv = buildCsvContent()
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/csv"
            putExtra(Intent.EXTRA_TITLE, "${sheetName}.csv")
        }
        startActivityForResult(i, 11)
    }
    @Deprecated("Deprecated")
    override fun onActivityResult(requestCode:Int,resultCode:Int,intent:Intent?) {
        super.onActivityResult(requestCode,resultCode,intent)
        if(resultCode!=RESULT_OK||intent?.data==null) return
        try {
            if(requestCode==11) {
                val destination = contentResolver.openOutputStream(intent.data!!, "wt")
                    ?: error("Could not open the selected CSV save destination")
                destination.use { output ->
                    // UTF-8 BOM helps Excel display non-English text correctly.
                    output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    output.write(pendingCsv.toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                status.text = "CSV saved • $sheetName.csv"
            } else if(requestCode==13) {
                saveXlsxWithCalc(intent.data!!)
            } else if(requestCode==15) {
                saveWorkbookPdf(intent.data!!, pendingPdfOptions)
            } else if(requestCode==12) {
                val csvText = contentResolver.openInputStream(intent.data!!)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Could not read the selected CSV file")
                // CSV is a separate document, not another sheet inside the previously open
                // Excel workbook. Replace the old workbook state so stale Excel tabs/data
                // cannot remain visible after importing a CSV.
                val parsedRows = parseCsvDocument(csvText.removePrefix("\uFEFF"))
                val csvColumnCount = parsedRows.maxOfOrNull { it.size } ?: 1
                ensureColumnCapacity(csvColumnCount.coerceAtLeast(26))
                val displayName = contentResolver.query(intent.data!!, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
                } ?: "Imported.csv"
                val importedSheetName = displayName.substringBeforeLast('.', displayName)
                    .ifBlank { "Imported" }.take(31)
                sheets.clear()
                styles.clear()
                mergedRangesBySheet.clear()
                undoHistory.clear()
                redoHistory.clear()
                formulaDisplayCache.clear()
                clearFormulaSpillCache()
                columnWidthsBySheet.clear()
                wrappedRowsBySheet.clear()
                sheetName = importedSheetName
                selected = "A1"
                val importedCells = mutableMapOf<String, String>()
                parsedRows.take(10000).forEachIndexed { r, values ->
                    values.forEachIndexed { c, value ->
                        if (value.isNotEmpty()) importedCells["${colName(c)}${r + 1}"] = value
                    }
                }
                sheets[sheetName] = importedCells
                styles[sheetName] = mutableMapOf()
                rowCount = max(50, parsedRows.size.coerceAtMost(10000))
                cachedExplicitLineCountsByRow = null
                selectedRangeCells = emptyList()
                selectedRangeLabel = null
                filterColumn = null
                filterText = null
                filterCriteria.clear()
                tableHeaderRow = null
                render()
                cellName.text = selected
                formula.setText(data[selected].orEmpty())
                resetWorksheetHorizontalScroll()
                status.text = "CSV opened • $displayName"
            } else if(requestCode==14) {
                val loaded = contentResolver.openInputStream(intent.data!!)?.use { XlsxCodec.read(it) } ?: error("Could not open workbook")
                val importedColumnCount = requiredColumnsForWorkbook(loaded.sheets, loaded.styles, loaded.mergedRanges)
                ensureColumnCapacity(importedColumnCount)
                sheets.clear(); sheets.putAll(loaded.sheets)
                styles.clear(); styles.putAll(loaded.styles)
                mergedRangesBySheet.clear()
                loaded.mergedRanges.forEach { (name, ranges) -> mergedRangesBySheet[name] = ranges.toMutableList() }
                formulaDisplayCache.clear()
                reportingMetadata = loaded.reportingMetadata
                nativeShapes.clear(); restoreNativeShapesFromMetadata()
                val lastCellRow = sheets.values.flatMap { it.keys }.mapNotNull { Regex("[A-Z]+([0-9]+)").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 50
                val lastMergeRow = mergedRangesBySheet.values.flatten().flatMap { it.split(":") }.mapNotNull { Regex("[A-Z]+([0-9]+)").matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 50
                rowCount = max(50, max(lastCellRow, lastMergeRow))
                loaded.sheets.keys.forEach { styles.getOrPut(it) { mutableMapOf() } }
                if (sheets.isEmpty()) { sheets["Sheet1"] = mutableMapOf(); styles["Sheet1"] = mutableMapOf() }
                sheetName = sheets.keys.first(); selected = "A1"; render(); cellName.text=selected; formula.setText(data[selected].orEmpty()); resetWorksheetHorizontalScroll()
                status.text="Excel workbook opened • ${sheets.size} sheet(s)"
            }
        } catch(e:Exception) { status.text="File error: ${e.message ?: "unknown"}" }
    }
    /** Parse a complete CSV document, including quoted commas and embedded newlines. */
    private fun parseCsvDocument(source: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < source.length) {
            val ch = source[i]
            when {
                ch == '"' && quoted && i + 1 < source.length && source[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                (ch == ',' || ch == '\n' || ch == '\r') && !quoted -> {
                    row.add(cell.toString()); cell.setLength(0)
                    if (ch == ',') {
                        // Continue the current row.
                    } else {
                        if (ch == '\r' && i + 1 < source.length && source[i + 1] == '\n') i++
                        rows.add(row); row = mutableListOf()
                    }
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty() || source.isEmpty() || (!source.endsWith("\\n") && !source.endsWith("\\r"))) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows
    }

    private fun parseCsv(line:String):List<String> {
        val out=mutableListOf<String>(); val cur=StringBuilder(); var quoted=false; var i=0
        while(i<line.length) {
            val ch=line[i]
            if(ch=='"') { if(quoted&&i+1<line.length&&line[i+1]=='"') { cur.append('"'); i++ } else quoted=!quoted }
            else if(ch==','&&!quoted) { out.add(cur.toString()); cur.setLength(0) } else cur.append(ch)
            i++
        }
        out.add(cur.toString()); return out
    }
}

/**
 * Restrict local evaluation of direct references to values whose type/error marker
 * POI's workbook bridge may coerce. Ordinary formulas remain on the POI-first path.
 */
internal fun shouldUseLocalReferenceResult(expression: String, cells: Map<String, String>): Boolean {
    val match = Regex("(?i)^\\$?([A-Z]{1,3})\\$?(\\d+)$").matchEntire(expression.trim()) ?: return false
    val address = match.groupValues[1].uppercase(Locale.US) + match.groupValues[2]
    val source = cells[address] ?: return false
    if (source.equals("TRUE", ignoreCase = true) || source.equals("FALSE", ignoreCase = true) || source.startsWith("#")) return true
    if (!source.trimStart().startsWith("=")) return false
    val nestedExpression = source.trimStart().drop(1).trim()
    return Regex("(?i)^(XOR|VLOOKUP|MATCH|NA|INDEX)\\s*\\(").containsMatchIn(nestedExpression)
}

internal class FormulaEngine(private val cells:Map<String,String>) {
    /**
     * Evaluates common text-producing formulas separately from numeric formulas.
     * Returns null when the expression should be handled by the numeric evaluator.
     */
    fun evalText(expr: String): String? {
        val s = expr.trim()
        // Preserve text, Boolean and Excel-error values when a formula directly
        // references another cell (for example =D29 or =D31).
        // Numeric references fall through to the numeric evaluator so cell number
        // formatting and existing numeric behavior remain unchanged.
        val directReference = Regex("(?i)^\\$?([A-Z]{1,3})\\$?(\\d+)$").matchEntire(s)
        if (directReference != null) {
            val address = directReference.groupValues[1].uppercase(Locale.US) + directReference.groupValues[2]
            val referenced = cells[address] ?: return ""
            if (referenced.startsWith("=")) {
                val nested = referenced.drop(1)
                return evalText(nested) ?: runCatching { formatSimple(eval(nested)) }
                    .getOrElse { error -> error.message?.takeIf { it.startsWith("#") } ?: "#ERROR" }
            }
            if (referenced.startsWith("#")) return referenced
            if (referenced.equals("TRUE", true) || referenced.equals("FALSE", true)) return referenced.uppercase(Locale.US)
            if (referenced.toDoubleOrNull() == null) return referenced
            return null
        }
        // Preserve explicit Excel error literals and VALUE conversion errors.
        if (s.equals("#REF!", ignoreCase = true) || s.equals("#REF", ignoreCase = true)) return "#REF!"
        val valueCall = Regex("(?i)^VALUE\\((.*)\\)$").matchEntire(s)
        if (valueCall != null) {
            val argument = valueCall.groupValues[1].trim()
            val textValue = if (argument.startsWith("\"") && argument.endsWith("\"") && argument.length >= 2)
                argument.substring(1, argument.length - 1).replace("\"\"", "\"")
            else argument
            return textValue.trim().toDoubleOrNull()?.let { formatSimple(it) } ?: "#VALUE!"
        }
        if (s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) return s.substring(1, s.length - 1).replace("\"\"", "\"")
        val ifErrorMatch = Regex("(?i)^(IFERROR|IFNA)\\((.*)\\)$").matchEntire(s)
        if (ifErrorMatch != null) {
            val errorFunction = ifErrorMatch.groupValues[1].uppercase(Locale.US)
            val args = splitArgs(ifErrorMatch.groupValues[2])
            if (args.size >= 2) {
                val first = args[0].trim()
                val result = runCatching { evalText(first) ?: formatSimple(eval(first)) }.getOrNull()
                val isError = result != null && (result.startsWith("#") || result == "#ERROR")
                if (result != null && (errorFunction == "IFERROR" && !isError || errorFunction == "IFNA" && result != "#N/A")) return result
                return evalText(args[1]) ?: runCatching { formatSimple(eval(args[1])) }.getOrElse { args[1].trim().trim('"') }
            }
            return null
        }
        val ifMatch = Regex("(?i)^IF\\((.*)\\)$").matchEntire(s)
        if (ifMatch != null) {
            val args = splitArgs(ifMatch.groupValues[1])
            if (args.size >= 3) {
                val chosen = if (condition(args[0])) args[1] else args[2]
                val direct = evalText(chosen)
                if (direct != null) return direct
                // A cell reference in the selected branch may contain text.
                val ref = chosen.trim().uppercase(Locale.US)
                if (Regex("^[A-Z]+[0-9]+$").matches(ref)) {
                    val cell = cells[ref] ?: ""
                    if (cell.startsWith("=")) return evalText(cell.drop(1)) ?: eval(cell.drop(1)).let { formatSimple(it) }
                    if (cell.toDoubleOrNull() == null) return cell
                }
            }
            return null
        }
        val call = Regex("(?i)^(XLOOKUP|VLOOKUP|MATCH|NA|INDEX|XOR|CONCATENATE|CONCAT|LEFT|RIGHT|MID|LEN|LOWER|UPPER|TRIM|PROPER|SUBSTITUTE|REPLACE|FIND|SEARCH|TEXTJOIN)\\((.*)\\)$").matchEntire(s) ?: return null
        val name = call.groupValues[1].uppercase(Locale.US)
        val args = splitArgs(call.groupValues[2])
        fun textArg(arg: String): String {
            val a = arg.trim()
            if (a.startsWith("\"") && a.endsWith("\"") && a.length >= 2) return a.substring(1, a.length - 1).replace("\"\"", "\"")
            val ref = a.uppercase(Locale.US)
            if (Regex("^[A-Z]+[0-9]+$").matches(ref)) {
                val raw = cells[ref] ?: ""
                if (raw.startsWith("=")) return evalText(raw.drop(1)) ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrDefault("#ERROR")
                return raw
            }
            return runCatching { formatSimple(eval(a)) }.getOrElse { a }
        }
        // NA() is an explicit Excel error value, not an unrecognized formula.
        if (name == "NA") {
            // splitArgs("") returns a single empty item, so args.isEmpty()
            // incorrectly classified the valid NA() call as an invalid argument.
            // Excel NA takes no arguments; whitespace inside the parentheses is OK.
            return if (call.groupValues[2].isBlank()) "#N/A" else "#VALUE!"
        }
        // INDEX(reference, row_num, [column_num]) for a cell range.
        // Return Excel's #REF! when the requested row/column is outside the range.
        if (name == "INDEX") {
            if (args.size !in 2..3) return "#VALUE!"
            val rangeSpec = args[0].trim().replace("$", "")
            val bounds = rangeSpec.split(":")
            if (bounds.size !in 1..2) return "#REF!"
            val start = runCatching { splitAddress(bounds[0]) }.getOrNull() ?: return "#REF!"
            val end = if (bounds.size == 2) {
                runCatching { splitAddress(bounds[1]) }.getOrNull() ?: return "#REF!"
            } else start
            val minCol = minOf(start.first, end.first)
            val maxCol = maxOf(start.first, end.first)
            val minRow = minOf(start.second, end.second)
            val maxRow = maxOf(start.second, end.second)
            val rowCount = maxRow - minRow + 1
            val colCount = maxCol - minCol + 1
            val rowNum = runCatching { eval(args[1]).toInt() }.getOrElse { return "#VALUE!" }
            val colNum = if (args.size >= 3) {
                runCatching { eval(args[2]).toInt() }.getOrElse { return "#VALUE!" }
            } else 1
            if (rowNum < 1 || colNum < 1 || rowNum > rowCount || colNum > colCount) return "#REF!"
            val address = col(minCol + colNum - 1) + (minRow + rowNum - 1)
            val raw = cells[address].orEmpty()
            if (!raw.startsWith("=")) return raw
            return evalText(raw.drop(1))
                ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrElse { error ->
                    error.message?.takeIf { it.startsWith("#") } ?: "#ERROR"
                }
        }
        if (name == "XLOOKUP") {
            if (args.size !in 3..6) return "#VALUE!"
            val lookup = textArg(args[0])
            val lookupCells = range(args[1])
            val returnCells = range(args[2])
            if (lookupCells.size != returnCells.size) return "#VALUE!"
            val notFound = if (args.size >= 4) textArg(args[3]) else "#N/A"
            val matchMode = if (args.size >= 5) runCatching { eval(args[4]).toInt() }.getOrDefault(0) else 0
            val searchMode = if (args.size >= 6) runCatching { eval(args[5]).toInt() }.getOrDefault(1) else 1
            if (matchMode !in listOf(-1, 0, 1, 2) || searchMode !in listOf(-2, -1, 1, 2)) return "#VALUE!"
            fun normalized(v: String): String = v.trim().toDoubleOrNull()?.let { String.format(Locale.US, "%.12g", it) } ?: v.trim().lowercase(Locale.US)
            val indices = if (searchMode == -1 || searchMode == -2) lookupCells.indices.reversed() else lookupCells.indices
            for (i in indices) {
                val raw = cells[lookupCells[i]].orEmpty()
                val value = if (raw.startsWith("=")) evalText(raw.drop(1)) ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrDefault("#ERROR") else raw
                val exact = normalized(value) == normalized(lookup)
                val wildcard = matchMode == 2 && Regex("^" + Regex.escape(lookup).replace("\\*", ".*").replace("\\?", ".") + "$", RegexOption.IGNORE_CASE).matches(value)
                if (exact || wildcard) return textArg(returnCells[i])
            }
            if (matchMode == -1 || matchMode == 1) {
                val target = lookup.trim().toDoubleOrNull()
                if (target != null) {
                    val candidates = lookupCells.indices.mapNotNull { i ->
                        val raw = cells[lookupCells[i]].orEmpty()
                        val n = raw.trim().toDoubleOrNull()
                        if (n != null && (if (matchMode == -1) n <= target else n >= target)) Triple(n, i, returnCells[i]) else null
                    }
                    val chosen = if (matchMode == -1) candidates.maxByOrNull { it.first } else candidates.minByOrNull { it.first }
                    if (chosen != null) return textArg(chosen.third)
                }
            }
            return notFound
        }
        if (name == "MATCH") {
            // Excel MATCH(lookup_value, lookup_array, [match_type]).
            // The lookup array must be a single row or a single column.
            if (args.size !in 2..3) return "#VALUE!"

            val lookup = textArg(args[0])
            val rangeSpec = args[1].trim().replace("$", "")
            val lookupCells = runCatching { range(rangeSpec) }.getOrElse { return "#REF!" }
            if (lookupCells.isEmpty()) return "#N/A"

            val bounds = rangeSpec.split(":")
            if (bounds.size > 2) return "#REF!"
            val start = runCatching { splitAddress(bounds[0]) }.getOrNull() ?: return "#REF!"
            val end = if (bounds.size == 2) {
                runCatching { splitAddress(bounds[1]) }.getOrNull() ?: return "#REF!"
            } else start
            if (start.first != end.first && start.second != end.second) return "#N/A"

            val matchType = if (args.size == 3) {
                runCatching { eval(args[2]).toInt() }.getOrElse { return "#VALUE!" }
            } else 1
            if (matchType !in listOf(-1, 0, 1)) return "#VALUE!"

            fun cellValue(address: String): String {
                val raw = cells[address].orEmpty()
                if (!raw.startsWith("=")) return raw
                return evalText(raw.drop(1))
                    ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrDefault("#ERROR")
            }

            fun normalized(value: String): String {
                val trimmed = value.trim()
                return trimmed.toDoubleOrNull()?.let {
                    String.format(Locale.US, "%.12g", it)
                } ?: trimmed.lowercase(Locale.US)
            }

            // Exact match: return the first matching position; missing values are #N/A.
            if (matchType == 0) {
                val wanted = normalized(lookup)
                val index = lookupCells.indexOfFirst { normalized(cellValue(it)) == wanted }
                return if (index >= 0) (index + 1).toString() else "#N/A"
            }

            // Approximate numeric modes: MATCH type 1 chooses the largest value
            // <= lookup_value; type -1 chooses the smallest value >= lookup_value.
            val target = lookup.trim().toDoubleOrNull() ?: return "#N/A"
            val candidates = lookupCells.mapIndexedNotNull { index, address ->
                val value = cellValue(address).trim().toDoubleOrNull() ?: return@mapIndexedNotNull null
                val qualifies = if (matchType == 1) value <= target else value >= target
                if (qualifies) Triple(value, index, address) else null
            }
            val chosen = if (matchType == 1) {
                candidates.maxWithOrNull(compareBy<Triple<Double, Int, String>> { it.first }.thenBy { it.second })
            } else {
                candidates.minWithOrNull(compareBy<Triple<Double, Int, String>> { it.first }.thenBy { it.second })
            }
            return chosen?.second?.plus(1)?.toString() ?: "#N/A"
        }
        if (name == "XOR") {
            if (args.isEmpty()) return "#VALUE!"
            return if (args.count { condition(it) } % 2 == 1) "TRUE" else "FALSE"
        }
        if (name == "VLOOKUP") {
            if (args.size !in 3..4) return "#VALUE!"
            val lookup = textArg(args[0])
            // Normalize absolute-reference markers only for this VLOOKUP range.
            val tableSpec = args[1].trim().replace("$", "")
            val tableCells = range(tableSpec)
            val bounds = tableSpec.split(":")
            if (bounds.size != 2) return "#VALUE!"
            val start = runCatching { splitAddress(bounds[0]) }.getOrNull() ?: return "#VALUE!"
            val end = runCatching { splitAddress(bounds[1]) }.getOrNull() ?: return "#VALUE!"
            val width = kotlin.math.abs(end.first - start.first) + 1
            val height = kotlin.math.abs(end.second - start.second) + 1
            val colIndex = runCatching { eval(args[2]).toInt() }.getOrDefault(0)
            if (colIndex < 1 || colIndex > width) return "#REF!"
            val approximate = args.size == 4 && textArg(args[3]).equals("TRUE", true)
            fun norm(v: String): String = v.trim().toDoubleOrNull()?.let { String.format(Locale.US, "%.12g", it) } ?: v.trim().lowercase(Locale.US)
            var selectedRow = -1
            var bestNumeric = Double.NEGATIVE_INFINITY
            for (r in 0 until height) {
                val keyIndex = r * width
                val address = tableCells.getOrNull(keyIndex) ?: continue
                val raw = cells[address].orEmpty()
                val value = if (raw.startsWith("=")) evalText(raw.drop(1)) ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrDefault("#ERROR") else raw
                if (norm(value) == norm(lookup)) { selectedRow = r; break }
                if (approximate) {
                    val n = value.trim().toDoubleOrNull(); val target = lookup.trim().toDoubleOrNull()
                    if (n != null && target != null && n <= target && n > bestNumeric) { bestNumeric = n; selectedRow = r }
                }
            }
            if (selectedRow < 0) return "#N/A"
            return textArg(tableCells[selectedRow * width + colIndex - 1])
        }
        val joined = args.joinToString("") { textArg(it) }
        return when (name) {
            "CONCAT", "CONCATENATE" -> joined
            "LEFT" -> { val t = textArg(args.getOrElse(0) { "\\\"\\\"" }); t.take((args.getOrNull(1)?.let { runCatching { eval(it).toInt() }.getOrNull() } ?: 1).coerceAtLeast(0)) }
            "RIGHT" -> { val t = textArg(args.getOrElse(0) { "\\\"\\\"" }); t.takeLast((args.getOrNull(1)?.let { runCatching { eval(it).toInt() }.getOrNull() } ?: 1).coerceAtLeast(0)) }
            "MID" -> { val t = textArg(args.getOrElse(0) { "\\\"\\\"" }); val start = (args.getOrNull(1)?.let { runCatching { eval(it).toInt() }.getOrNull() } ?: 1).coerceAtLeast(1) - 1; val count = (args.getOrNull(2)?.let { runCatching { eval(it).toInt() }.getOrNull() } ?: 0).coerceAtLeast(0); t.drop(start).take(count) }
            "LEN" -> textArg(args.getOrElse(0) { "\\\"\\\"" }).length.toString()
            "LOWER" -> textArg(args.getOrElse(0) { "\\\"\\\"" }).lowercase(Locale.US)
            "UPPER" -> textArg(args.getOrElse(0) { "\\\"\\\"" }).uppercase(Locale.US)
            "TRIM" -> textArg(args.getOrElse(0) { "\\\"\\\"" }).trim().replace(Regex("\\s+"), " ")
            "PROPER" -> Regex("\\b\\w").replace(textArg(args.getOrElse(0) { "\"\"" }).lowercase(Locale.US)) { match -> match.value.uppercase(Locale.US) }
            "SUBSTITUTE" -> {
                val source = textArg(args.getOrElse(0) { "\"\"" })
                val oldText = textArg(args.getOrElse(1) { "\"\"" })
                val newText = textArg(args.getOrElse(2) { "\"\"" })
                if (oldText.isEmpty()) source else if (args.size >= 4) {
                    val instance = runCatching { eval(args[3]).toInt() }.getOrDefault(1).coerceAtLeast(1)
                    var seen = 0; var from = 0; var result = source
                    while (true) { val at = result.indexOf(oldText, from); if (at < 0) break; seen++; if (seen == instance) { result = result.substring(0, at) + newText + result.substring(at + oldText.length); break }; from = at + oldText.length }
                    result
                } else source.replace(oldText, newText)
            }
            "REPLACE" -> { val source = textArg(args.getOrElse(0) { "\"\"" }); val start = (runCatching { eval(args.getOrElse(1) { "1" }).toInt() }.getOrDefault(1) - 1).coerceAtLeast(0); val count = runCatching { eval(args.getOrElse(2) { "0" }).toInt() }.getOrDefault(0).coerceAtLeast(0); val replacement = textArg(args.getOrElse(3) { "\"\"" }); source.take(start) + replacement + source.drop((start + count).coerceAtMost(source.length)) }
            "FIND", "SEARCH" -> { val find = textArg(args.getOrElse(0) { "\"\"" }); val source = textArg(args.getOrElse(1) { "\"\"" }); val start = (runCatching { eval(args.getOrElse(2) { "1" }).toInt() }.getOrDefault(1) - 1).coerceAtLeast(0).coerceAtMost(source.length); val haystack = if (name == "SEARCH") source.lowercase(Locale.US) else source; val needle = if (name == "SEARCH") find.lowercase(Locale.US) else find; val at = haystack.indexOf(needle, start); if (at < 0) error("Text not found") else (at + 1).toString() }
            "TEXTJOIN" -> { val delimiter = textArg(args.getOrElse(0) { "\"\"" }); val ignoreEmpty = textArg(args.getOrElse(1) { "TRUE" }).equals("TRUE", true); args.drop(2).flatMap { a -> if (a.contains(":")) range(a).map { textArg(it) } else listOf(textArg(a)) }.let { values -> (if (ignoreEmpty) values.filter { it.isNotEmpty() } else values).joinToString(delimiter) } }
            else -> null
        }
    }

    private fun formatSimple(value: Double): String =
        if (value.isNaN() || value.isInfinite()) "#NUM!" else if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.4f", value)

    fun eval(expr:String):Double {
        val s=expr.trim()
        if (Regex("(?i)^TODAY\\(\\)$").matches(s)) return ChronoUnit.DAYS.between(LocalDate.of(1899,12,30), LocalDate.now()).toDouble()
        if (Regex("(?i)^NOW\\(\\)$").matches(s)) {
            val now=LocalDateTime.now(); return ChronoUnit.DAYS.between(LocalDate.of(1899,12,30), now.toLocalDate()).toDouble() + (now.hour*3600+now.minute*60+now.second)/86400.0
        }
        val dateFn=Regex("(?i)^(DATE|YEAR|MONTH|DAY)\\((.*)\\)$").matchEntire(s)
        if(dateFn!=null) {
            val name=dateFn.groupValues[1].uppercase(Locale.US); val a=splitArgs(dateFn.groupValues[2])
            return when(name) {
                "DATE" -> { if(a.size!=3) error("DATE requires 3 arguments"); var year=eval(a[0]).toInt(); val month=eval(a[1]).toInt(); val day=eval(a[2]).toInt(); if(year<1900) year+=1900; LocalDate.of(year,1,1).plusMonths((month-1).toLong()).plusDays((day-1).toLong()).toEpochDay().minus(LocalDate.of(1899,12,30).toEpochDay()).toDouble() }
                else -> { if(a.size!=1) error("Date function requires 1 argument"); val date=LocalDate.of(1899,12,30).plusDays(eval(a[0]).toLong()); when(name) { "YEAR" -> date.year.toDouble(); "MONTH" -> date.monthValue.toDouble(); else -> date.dayOfMonth.toDouble() } }
            }
        }
        val fn=Regex("(?i)^(AVERAGEIFS|COUNTIFS|SUMIFS|MINIFS|MAXIFS|AVERAGEIF|COUNTIF|SUMIF|SUM|AVERAGE|MIN|MAX|MEDIAN|COUNT|COUNTA|PRODUCT|ABS|SQRT|INT|ROUNDUP|ROUNDDOWN|ROUND|CEILING|FLOOR|MOD|POWER|COUNTBLANK|SUBTOTAL)\\((.*)\\)$").matchEntire(s)
        if(fn!=null) {
            val name=fn.groupValues[1].uppercase(Locale.US)
            val args=splitArgs(fn.groupValues[2])
            if(name in listOf("SUM","AVERAGE","MIN","MAX","MEDIAN","COUNT","COUNTA","PRODUCT")) {
                val addresses = args.flatMap { arg -> if (arg.contains(":")) range(arg) else if (Regex("(?i)^[A-Z]+[0-9]+$").matches(arg.trim())) listOf(arg.trim().uppercase(Locale.US)) else emptyList() }
                val literals = args.filterNot { it.contains(":") || Regex("(?i)^[A-Z]+[0-9]+$").matches(it.trim()) }.mapNotNull { it.trim().toDoubleOrNull() }
                val rawValues = addresses.mapNotNull { cells[it] }
                val vals = addresses.mapNotNull { numeric(it) } + literals
                return when(name) {
                    "SUM" -> vals.sum()
                    "AVERAGE" -> if(vals.isEmpty()) 0.0 else vals.average()
                    "MIN" -> vals.minOrNull() ?: 0.0
                    "MAX" -> vals.maxOrNull() ?: 0.0
                    "MEDIAN" -> if (vals.isEmpty()) 0.0 else vals.sorted().let { sorted -> if (sorted.size % 2 == 1) sorted[sorted.size/2] else (sorted[sorted.size/2-1] + sorted[sorted.size/2]) / 2.0 }
                    "COUNT" -> vals.size.toDouble()
                    "COUNTA" -> (rawValues.count { it.isNotEmpty() } + literals.size).toDouble()
                    else -> vals.fold(1.0) { acc, v -> acc * v }
                }
            }
            if(name=="ABS" && args.size==1) return kotlin.math.abs(eval(args[0]))
            if(name=="SQRT" && args.size==1) return kotlin.math.sqrt(eval(args[0]))
            if(name=="INT" && args.size==1) return kotlin.math.floor(eval(args[0]))
            if(name=="ROUNDUP" && args.isNotEmpty()) { val n=if(args.size>1) eval(args[1]).toInt().coerceIn(0,10) else 0; val f=Math.pow(10.0,n.toDouble()); return kotlin.math.ceil(eval(args[0])*f)/f }
            if(name=="ROUNDDOWN" && args.isNotEmpty()) { val n=if(args.size>1) eval(args[1]).toInt().coerceIn(0,10) else 0; val f=Math.pow(10.0,n.toDouble()); return kotlin.math.floor(eval(args[0])*f)/f }
            if(name=="CEILING" && args.size==2) { val x=eval(args[0]); val sig=kotlin.math.abs(eval(args[1])); if(sig==0.0) return 0.0; return kotlin.math.ceil(x/sig)*sig }
            if(name=="FLOOR" && args.size==2) { val x=eval(args[0]); val sig=kotlin.math.abs(eval(args[1])); if(sig==0.0) return 0.0; return kotlin.math.floor(x/sig)*sig }
            if(name=="ROUND" && args.isNotEmpty()) { val n=if(args.size>1) eval(args[1]).toInt().coerceIn(0,10) else 0; val f=Math.pow(10.0,n.toDouble()); return kotlin.math.round(eval(args[0])*f)/f }
            if(name=="MOD" && args.size==2) return eval(args[0]) % eval(args[1])
            if(name=="POWER" && args.size==2) return Math.pow(eval(args[0]),eval(args[1]))
            if(name=="AVERAGEIF" && args.size in 2..3) {
                val criteriaRange=range(args[0]); val valueRange=if(args.size==3) range(args[2]) else criteriaRange
                if(criteriaRange.size!=valueRange.size) error("Range size mismatch")
                val nums=criteriaRange.indices.filter { matches(cells[criteriaRange[it]].orEmpty(),args[1]) }.mapNotNull { numeric(valueRange[it]) }
                return if(nums.isEmpty()) 0.0 else nums.average()
            }
            if(name in listOf("SUMIFS","COUNTIFS","AVERAGEIFS","MINIFS","MAXIFS")) {
                val hasValueRange=name in listOf("SUMIFS","AVERAGEIFS","MINIFS","MAXIFS")
                val offset=if(hasValueRange) 1 else 0
                if(args.size < offset+2 || (args.size-offset)%2!=0) error("Invalid criteria arguments")
                val valueRange=if(hasValueRange) range(args[0]) else emptyList()
                val pairs=args.drop(offset)
                val criteriaRanges=pairs.filterIndexed { i, _ -> i%2==0 }.map { range(it) }
                val criteria=pairs.filterIndexed { i, _ -> i%2==1 }
                val size=criteriaRanges.firstOrNull()?.size ?: 0
                if(criteriaRanges.any { it.size!=size } || (hasValueRange && valueRange.size!=size)) error("Range size mismatch")
                val selected=(0 until size).filter { i -> criteriaRanges.indices.all { j -> matches(cells[criteriaRanges[j][i]].orEmpty(),criteria[j]) } }
                if(name=="COUNTIFS") return selected.size.toDouble()
                val nums=selected.mapNotNull { numeric(valueRange[it]) }
                return when(name) { "SUMIFS" -> nums.sum(); "AVERAGEIFS" -> if(nums.isEmpty()) 0.0 else nums.average(); "MINIFS" -> nums.minOrNull()?:0.0; else -> nums.maxOrNull()?:0.0 }
            }
            if(name=="COUNTIF" && args.size==2) return range(args[0]).count { matches(cells[it].orEmpty(),args[1]) }.toDouble()
            if(name=="COUNTBLANK" && args.size==1) return range(args[0]).count { cells[it].isNullOrEmpty() }.toDouble()
            if(name=="SUBTOTAL" && args.size>=2) {
                val code = eval(args[0]).toInt()
                val values = range(args[1]).mapNotNull { numeric(it) }
                return when (code) { 1 -> values.average().takeUnless { it.isNaN() } ?: 0.0; 2 -> values.size.toDouble(); 4 -> values.maxOrNull() ?: 0.0; 5 -> values.minOrNull() ?: 0.0; 9 -> values.sum(); else -> error("Unsupported SUBTOTAL code") }
            }
            if(name=="SUMIF" && args.size>=2) {
                val criteria=range(args[0]); val sumRange=if(args.size>2) range(args[2]) else criteria
                return criteria.indices.filter { matches(cells[criteria[it]].orEmpty(),args[1]) }.sumOf { i -> numeric(sumRange.getOrElse(i){""})?:0.0 }
            }
        }
        if(s.uppercase(Locale.US).startsWith("IF(") && s.endsWith(")")) {
            val a=splitArgs(s.substring(3,s.length-1))
            if(a.size>=3) return if(condition(a[0])) eval(a[1]) else eval(a[2])
        }
        if(s.uppercase(Locale.US).startsWith("AND(")||s.uppercase(Locale.US).startsWith("OR(")) {
            val and=s.uppercase(Locale.US).startsWith("AND("); val a=splitArgs(s.substring(s.indexOf('(')+1,s.length-1))
            return (if(and) a.all{condition(it)} else a.any{condition(it)}).asNum()
        }
        val expanded=Regex("(?i)\\b([A-Z]+\\d+)\\b").replace(s) { numeric(it.value)?.toString() ?: "0" }
        return ArithmeticParser(expanded).parse()
    }
    private fun numeric(address:String):Double? {
        val raw=cells[address.uppercase(Locale.US)] ?: return null
        if(raw.startsWith("=")) return try { eval(raw.drop(1)) } catch(_:Exception) { null }
        return raw.toDoubleOrNull()
    }
    private fun range(spec:String):List<String> {
        val parts=spec.trim().split(":"); if(parts.size!=2) return listOf(spec.trim().uppercase(Locale.US))
        val a=splitAddress(parts[0]); val b=splitAddress(parts[1]); val out=mutableListOf<String>()
        for(r in minOf(a.second,b.second)..maxOf(a.second,b.second)) for(c in minOf(a.first,b.first)..maxOf(a.first,b.first)) out.add("${col(c)}$r")
        return out
    }
    private fun splitAddress(s:String):Pair<Int,Int> {
        val m=Regex("([A-Z]+)(\\d+)").matchEntire(s.trim().uppercase(Locale.US)) ?: error("Bad cell")
        var c=0; m.groupValues[1].forEach { c=c*26+(it-'A'+1) }; return c to m.groupValues[2].toInt()
    }
    private fun col(n0:Int):String { var n=n0; var out=""; while(n>0){val r=(n-1)%26;out=('A'.code+r).toChar()+out;n=(n-1)/26};return out }
    private fun splitArgs(s:String):List<String> {
        val out=mutableListOf<String>(); val cur=StringBuilder(); var depth=0; var quote=false
        s.forEach { ch ->
            if(ch=='"') quote=!quote
            if(!quote) { if(ch=='(') depth++; if(ch==')') depth-- }
            if(ch==','&&depth==0&&!quote) { out.add(cur.toString().trim());cur.setLength(0) } else cur.append(ch)
        }
        out.add(cur.toString().trim()); return out
    }
    private fun condition(s:String):Boolean {
        val literal = s.trim()
        if (literal.equals("TRUE", ignoreCase = true)) return true
        if (literal.equals("FALSE", ignoreCase = true)) return false
        val m=Regex("(.+?)(>=|<=|<>|=|>|<)(.+)").matchEntire(literal)
        if(m!=null) {
            val a=atom(m.groupValues[1]); val b=atom(m.groupValues[3])
            return when(m.groupValues[2]) { "="->a==b; "<>"->a!=b; ">"->a>b; "<"->a<b; ">="->a>=b; else->a<=b }
        }
        return try { eval(s)!=0.0 } catch(_:Exception) { s.trim().equals("TRUE",true) }
    }
    private fun atom(s:String):Double {
        val token = s.trim()
        val t = token.trim('"')
        val ref = token.uppercase(Locale.US)
        if (Regex("^\\$?[A-Z]{1,3}\\$?\\d+$").matches(ref)) {
            val address = ref.replace("$", "")
            val raw = cells[address].orEmpty()
            val resolved = if (raw.startsWith("=")) {
                evalText(raw.drop(1)) ?: runCatching { formatSimple(eval(raw.drop(1))) }.getOrDefault("#ERROR")
            } else raw
            return resolved.toDoubleOrNull() ?: resolved.hashCode().toDouble()
        }
        return t.toDoubleOrNull() ?: numeric(t) ?: t.hashCode().toDouble()
    }
    private fun matches(value:String,criterion:String):Boolean {
        val c=criterion.trim().trim('"')
        val m=Regex("^(>=|<=|<>|>|<|=)(.*)$").matchEntire(c)
        if(m!=null) {
            val rhs=m.groupValues[2].trim()
            val left=value.toDoubleOrNull()
            val right=rhs.toDoubleOrNull()
            if(left!=null && right!=null) {
                return when(m.groupValues[1]) { ">"->left>right; "<"->left<right; ">="->left>=right; "<="->left<=right; "<>"->left!=right; else->left==right }
            }
            return when(m.groupValues[1]) { "=" -> value.equals(rhs,true); "<>" -> !value.equals(rhs,true); else -> false }
        }
        val leftNumber=value.toDoubleOrNull(); val rightNumber=c.toDoubleOrNull()
        return value.equals(c,true) || (leftNumber!=null && rightNumber!=null && leftNumber==rightNumber)
    }
    private fun Boolean.asNum()=if(this) 1.0 else 0.0
}

private class ArithmeticParser(private val source:String) {
    private var pos=0
    fun parse():Double { val v=expression(); skip(); if(pos<source.length) error("Unexpected input"); return v }
    private fun expression():Double { var x=term(); while(true) { skip(); if(eat('+')) x+=term() else if(eat('-')) x-=term() else return x } }
    private fun term():Double {
        var x=factor()
        while(true) {
            skip()
            if(eat('*')) x*=factor()
            else if(eat('/')) {
                val divisor = factor()
                if (divisor == 0.0) throw IllegalStateException("#DIV/0!")
                x /= divisor
            } else return x
        }
    }
    private fun factor():Double {
        skip(); if(eat('+')) return factor(); if(eat('-')) return -factor()
        if(eat('(')) { val v=expression(); if(!eat(')')) error("Missing )"); return v }
        val start=pos; while(pos<source.length&&(source[pos].isDigit()||source[pos]=='.')) pos++
        if(start==pos) error("Number expected")
        return source.substring(start,pos).toDouble()
    }
    private fun skip(){while(pos<source.length&&source[pos].isWhitespace())pos++}
    private fun eat(c:Char):Boolean{skip();if(pos<source.length&&source[pos]==c){pos++;return true};return false}
}

