package com.meraj.niceexcel

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.view.Gravity
import java.io.OutputStream
import java.util.Locale

/** Native Android PDF export for Nice Excel worksheets. */
internal object NativePdfExporter {
    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595
    private const val LEFT = 28f
    private const val TOP = 52f
    private const val ROW_HEIGHT = 22f
    private const val ROW_HEADER_WIDTH = 42f
    private const val COL_WIDTH = 94f
    private const val COLS_PER_PAGE = 8
    private const val ROWS_PER_PAGE = 21

    fun write(output: OutputStream, sheets: Map<String, out Map<String, String>>, styles: Map<String, out Map<String, CellStyle>>) {
        val document = PdfDocument()
        try {
            val names = sheets.keys.toList().ifEmpty { listOf("Sheet1") }
            val pagePlans = mutableListOf<Triple<String, IntRange, IntRange>>()
            names.forEach { name ->
                val cells = sheets[name].orEmpty()
                var lastRow = 1
                var lastCol = 0
                val pattern = Regex("^([A-Z]+)([0-9]+)$", RegexOption.IGNORE_CASE)
                cells.forEach cellLoop@{ (address, value) ->
                    if (value.isBlank()) return@cellLoop
                    val m = pattern.matchEntire(address) ?: return@cellLoop
                    lastRow = maxOf(lastRow, m.groupValues[2].toIntOrNull() ?: 1)
                    var col = 0
                    m.groupValues[1].uppercase(Locale.ROOT).forEach { col = col * 26 + (it - 'A' + 1) }
                    lastCol = maxOf(lastCol, col - 1)
                }
                (1..lastRow step ROWS_PER_PAGE).forEach { rs ->
                    (0..lastCol.coerceAtLeast(0) step COLS_PER_PAGE).forEach { cs ->
                        pagePlans += Triple(name, rs..minOf(lastRow, rs + ROWS_PER_PAGE - 1), cs..minOf(lastCol, cs + COLS_PER_PAGE - 1))
                    }
                }
            }

            pagePlans.forEachIndexed { index, plan ->
                val (sheetName, rows, cols) = plan
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
                val canvas = page.canvas
                val cells = sheets[sheetName].orEmpty()
                val cellStyles = styles[sheetName].orEmpty()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF17212B.toInt()
                    textSize = 17f
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }
                canvas.drawText(sheetName, LEFT, 29f, paint)
                paint.textSize = 8f
                paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                paint.color = 0xFF64748B.toInt()
                canvas.drawText("Nice Excel • ${index + 1}/${pagePlans.size}", PAGE_WIDTH - 130f, 29f, paint)

                val tableWidth = ROW_HEADER_WIDTH + (cols.last - cols.first + 1).coerceAtLeast(1) * COL_WIDTH
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8EEF5.toInt(); style = Paint.Style.FILL }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.6f }
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF17212B.toInt(); textSize = 9f
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                }
                val rowHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF1F5F9.toInt(); style = Paint.Style.FILL }

                var y = TOP
                canvas.drawRect(LEFT, y, LEFT + tableWidth, y + ROW_HEIGHT, headerPaint)
                canvas.drawRect(LEFT, y, LEFT + ROW_HEADER_WIDTH, y + ROW_HEIGHT, rowHeadPaint)
                canvas.drawText("#", LEFT + 14f, y + 15f, textPaint)
                cols.forEach { col ->
                    val x = LEFT + ROW_HEADER_WIDTH + (col - cols.first) * COL_WIDTH
                    canvas.drawRect(x, y, x + COL_WIDTH, y + ROW_HEIGHT, headerPaint)
                    canvas.drawText(columnName(col), x + 5f, y + 15f, textPaint)
                    canvas.drawRect(x, y, x + COL_WIDTH, y + ROW_HEIGHT, borderPaint)
                }
                canvas.drawRect(LEFT, y, LEFT + ROW_HEADER_WIDTH, y + ROW_HEIGHT, borderPaint)
                y += ROW_HEIGHT

                rows.forEach { row ->
                    canvas.drawRect(LEFT, y, LEFT + ROW_HEADER_WIDTH, y + ROW_HEIGHT, rowHeadPaint)
                    canvas.drawText(row.toString(), LEFT + 12f, y + 15f, textPaint)
                    canvas.drawRect(LEFT, y, LEFT + ROW_HEADER_WIDTH, y + ROW_HEIGHT, borderPaint)
                    cols.forEach { col ->
                        val address = columnName(col) + row
                        val x = LEFT + ROW_HEADER_WIDTH + (col - cols.first) * COL_WIDTH
                        val style = cellStyles[address]
                        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style?.fillColor ?: android.graphics.Color.WHITE; this.style = Paint.Style.FILL }
                        canvas.drawRect(x, y, x + COL_WIDTH, y + ROW_HEIGHT, fillPaint)
                        val cellBorderPaint = Paint(borderPaint).apply {
                            strokeWidth = when {
                                style?.thickBorder == true -> 1.5f
                                style?.border == true -> 0.9f
                                else -> 0.6f
                            }
                        }
                        canvas.drawRect(x, y, x + COL_WIDTH, y + ROW_HEIGHT, cellBorderPaint)
                        textPaint.color = style?.textColor ?: 0xFF17212B.toInt()
                        textPaint.textSize = (style?.fontSize ?: 9f).coerceIn(7f, 10f)
                        val typefaceStyle = (if (style?.bold == true) Typeface.BOLD else Typeface.NORMAL) or
                            (if (style?.italic == true) Typeface.ITALIC else Typeface.NORMAL)
                        textPaint.typeface = Typeface.create("sans-serif", typefaceStyle)
                        textPaint.isUnderlineText = style?.underline == true
                        val clipped = cells[address].orEmpty().replace('\n', ' ').replace('\r', ' ')
                        canvas.save()
                        canvas.clipRect(x + 3f, y + 1f, x + COL_WIDTH - 3f, y + ROW_HEIGHT - 1f)
                        val textWidth = textPaint.measureText(clipped)
                        val textX = when (style?.alignment) {
                            Gravity.CENTER -> x + (COL_WIDTH - textWidth) / 2f
                            Gravity.CENTER_VERTICAL or Gravity.END -> x + COL_WIDTH - textWidth - 4f
                            else -> x + 4f
                        }
                        canvas.drawText(clipped, textX, y + 15f, textPaint)
                        canvas.restore()
                    }
                    y += ROW_HEIGHT
                }
                paint.color = 0xFF64748B.toInt()
                paint.textSize = 7f
                canvas.drawText("Rows ${rows.first}–${rows.last} • Columns ${columnName(cols.first)}–${columnName(cols.last)}", LEFT, PAGE_HEIGHT - 14f, paint)
                document.finishPage(page)
            }
            document.writeTo(output)
            output.flush()
        } finally {
            document.close()
        }
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val result = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            result.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return result.reverse().toString()
    }
}
