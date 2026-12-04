package de.universalsign

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var signatureView: SignatureView? = null
    private var signatureDialog: android.app.AlertDialog? = null
    private var sourcePdf: ByteArray? = null
    private var sourceName: String = "Dokument.pdf"

    companion object {
        private const val REQUEST_OPEN_PDF = 100
        private const val REQUEST_SAVE_PDF = 101
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        buildHome()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun buildHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(Color.rgb(247, 249, 253))
        }
        val title = TextView(this).apply {
            text = "UniversalSign"
            textSize = 30f
            setTextColor(Color.rgb(9, 44, 91))
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Digital unterschreiben. Ohne separate Signaturdatei."
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 24)
        }
        val open = Button(this).apply {
            text = "PDF-Dokument öffnen"
            setOnClickListener {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/pdf"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivityForResult(i, REQUEST_OPEN_PDF)
            }
        }
        status = TextView(this).apply {
            text = "Öffne eine PDF-Datei oder teile eine PDF aus einer anderen App mit UniversalSign."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        root.addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(subtitle)
        root.addView(open)
        root.addView(status)
        setContentView(root)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            }
            else -> null
        }
        if (uri != null) loadPdf(uri)
    }

    @Deprecated("Deprecated in Android API, kept for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        if (requestCode == REQUEST_OPEN_PDF) loadPdf(data.data!!)
        if (requestCode == REQUEST_SAVE_PDF) saveSignedPdf(data.data!!)
    }

    private fun loadPdf(uri: Uri) {
        try {
            sourcePdf = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            sourceName = queryName(uri) ?: "Dokument.pdf"
            if (sourcePdf == null) throw IllegalStateException("Datei konnte nicht gelesen werden")
            status.text = "Geladen: $sourceName"
            showSignatureDialog()
        } catch (e: Exception) {
            toast("PDF konnte nicht geöffnet werden: ${e.message}")
        }
    }

    private fun queryName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (_: Exception) { null }
    }

    private fun showSignatureDialog() {
        val pad = SignatureView(this)
        signatureView = pad
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 18, 22, 18)
            setBackgroundColor(Color.WHITE)
        }
        val heading = TextView(this).apply {
            text = "Bitte unterschreiben"
            textSize = 21f
            setTextColor(Color.rgb(9, 44, 91))
            setPadding(0, 0, 0, 14)
        }
        val hint = TextView(this).apply {
            text = "Mit Finger oder Tablet-Stift im Feld unterschreiben."
            textSize = 13f
            setTextColor(Color.DKGRAY)
        }
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val clear = Button(this).apply { text = "Löschen"; setOnClickListener { pad.clear() } }
        val cancel = Button(this).apply { text = "Abbrechen"; setOnClickListener { pad.clear(); signatureView = null; signatureDialog?.dismiss(); showHomeStatus("Unterschrift abgebrochen.") } }
        val confirm = Button(this).apply {
            text = "Weiter"
            setOnClickListener {
                if (pad.isEmpty()) {
                    toast("Bitte zuerst unterschreiben.")
                } else {
                    val bytes = sourcePdf
                    if (bytes != null) {
                        val signed = addSignatureToFirstPage(bytes, pad.normalizedStrokes())
                        if (signed != null) {
                            pendingSignedPdf = signed
                            val name = sourceName.substringBeforeLast('.', sourceName) + "_unterschrieben.pdf"
                            val create = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_TITLE, name)
                            }
                            signatureDialog?.dismiss()
                            startActivityForResult(create, REQUEST_SAVE_PDF)
                        }
                    }
                    // Release the in-memory drawing after the PDF output has been prepared.
                    pad.clear()
                    signatureView = null
                }
            }
        }
        buttons.addView(clear, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(cancel, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(confirm, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        layout.addView(heading)
        layout.addView(hint)
        layout.addView(pad, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 360))
        layout.addView(buttons)
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(layout)
            .setCancelable(true)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setOnDismissListener { pad.clear(); signatureView = null; signatureDialog = null }
        signatureDialog = dialog
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private var pendingSignedPdf: ByteArray? = null

    private fun addSignatureToFirstPage(pdf: ByteArray, strokes: List<List<Pair<Float, Float>>>): ByteArray? {
        return try {
            val doc = PDDocument.load(pdf)
            if (doc.numberOfPages == 0) throw IllegalStateException("PDF enthält keine Seiten")
            val page = doc.getPage(0)
            val box = page.mediaBox
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.setStrokingColor(0, 0, 0)
                cs.setLineWidth(2.0f)
                cs.setLineCapStyle(1)
                cs.setLineJoinStyle(1)
                // Place signature near the bottom of page one, above a typical signature line.
                val targetW = box.width * 0.34f
                val targetH = box.height * 0.12f
                val left = box.width * 0.10f
                val bottom = box.height * 0.12f
                for (stroke in strokes) {
                    if (stroke.size < 2) continue
                    val first = stroke.first()
                    cs.moveTo(left + first.first * targetW, bottom + (1f - first.second) * targetH)
                    stroke.drop(1).forEach { p ->
                        cs.lineTo(left + p.first * targetW, bottom + (1f - p.second) * targetH)
                    }
                    cs.stroke()
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            doc.close()
            toast("Unterschrift wurde in die erste PDF-Seite eingefügt.")
            out.toByteArray()
        } catch (e: Exception) {
            toast("PDF konnte nicht signiert werden: ${e.message}")
            null
        }
    }

    private fun saveSignedPdf(uri: Uri) {
        val bytes = pendingSignedPdf ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            pendingSignedPdf = null
            sourcePdf = null
            status.text = "Fertig. Die unterschriebene PDF wurde gespeichert."
            toast("Unterschriebene PDF gespeichert.")
        } catch (e: Exception) {
            toast("Speichern fehlgeschlagen: ${e.message}")
        } finally {
            pendingSignedPdf = null
        }
    }

    private fun showHomeStatus(message: String) {
        status.text = message
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private class SignatureView(context: android.content.Context) : View(context) {
        private data class Point(val x: Float, val y: Float)
        private val strokes = mutableListOf<MutableList<Point>>()
        private var active: MutableList<Point>? = null
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 4.5f
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
        private val border = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 2f
        }
        init { setBackgroundColor(Color.rgb(255, 255, 255)) }

        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            canvas.drawRoundRect(2f, 2f, width - 2f, height - 2f, 12f, 12f, border)
            strokes.forEach { drawStroke(canvas, it) }
            active?.let { drawStroke(canvas, it) }
        }
        private fun drawStroke(canvas: android.graphics.Canvas, points: List<Point>) {
            if (points.isEmpty()) return
            val path = android.graphics.Path()
            path.moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { path.lineTo(it.x, it.y) }
            canvas.drawPath(path, paint)
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    active = mutableListOf(Point(event.x, event.y))
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    active?.add(Point(event.x, event.y))
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        active?.let { strokes.add(it) }
                        active = null
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> { active = null; invalidate(); return true }
            }
            return true
        }
        fun isEmpty() = strokes.isEmpty() && active.isNullOrEmpty()
        fun clear() { strokes.clear(); active = null; invalidate() }
        fun normalizedStrokes(): List<List<Pair<Float, Float>>> =
            strokes.map { stroke ->
                stroke.map { p ->
                    Pair((p.x / width.coerceAtLeast(1)).coerceIn(0f, 1f), (p.y / height.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
    }
}
