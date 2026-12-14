package com.example.data.local

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.AtomicFile
import com.example.domain.*
import java.io.*
import java.security.MessageDigest
import java.util.zip.*
import org.json.JSONObject

private val filename = Regex("[a-f0-9]{64}[.](img|jpg|pdf)")
private fun ByteArray.digest() = MessageDigest.getInstance("SHA-256").digest(this)
    .joinToString("") { "%02x".format(it) }

private fun InputStream.limited(max: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16384)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        require(out.size() + n <= max) { "الملف كبير جداً" }
        out.write(buffer, 0, n)
    }
}

class ShopFiles(private val context: Context) {
    private val folder = File(context.filesDir, "invoices").apply { mkdirs() }
    val snapshot = AtomicFile(File(context.filesDir, "last-catalog.json"))

    fun auto(json: String) {
        val out = snapshot.startWrite()
        try {
            out.write(json.toByteArray())
            snapshot.finishWrite(out)
        } catch (e: Exception) {
            snapshot.failWrite(out)
            throw e
        }
    }

    fun originals(uris: List<Uri>): List<File> {
        var remaining = 12 * 1024 * 1024
        return uris.map { uri ->
            val bytes = context.contentResolver.openInputStream(uri)!!.use { it.limited(remaining) }
            remaining -= bytes.size
            val ext = if (bytes.take(4).toByteArray().decodeToString() == "%PDF") ".pdf" else ".img"
            File(folder, bytes.digest() + ext).also { it.writeBytes(bytes) }
        }.distinct()
    }

    fun backup(stream: OutputStream, json: String) {
        ZipOutputStream(stream).use { zip ->
            zip.putNextEntry(ZipEntry("catalog.json"))
            zip.write(json.toByteArray())
            val bills = JSONObject(json).getJSONArray("bills")
            val names = mutableSetOf<String>()
            repeat(bills.length()) { i ->
                val files = bills.getJSONObject(i).getJSONObject("draft").getJSONArray("files")
                repeat(files.length()) { names += files.getString(it) }
            }
            names.forEach { name ->
                require(filename.matches(name))
                zip.putNextEntry(ZipEntry(name))
                File(folder, name).inputStream().use { it.copyTo(zip) }
            }
        }
    }

    fun restore(input: InputStream): String {
        val stream = input.buffered()
        stream.mark(4)
        val zipped = stream.read() == 80 && stream.read() == 75
        stream.reset()
        if (!zipped) return stream.limited(64 * 1024 * 1024).decodeToString()
        var json: String? = null
        ZipInputStream(stream).use { zip ->
            var budget = 1024 * 1024 * 1024
            while (true) {
                val name = zip.nextEntry?.name ?: break
                if (name == "catalog.json") {
                    require(json == null)
                    json = zip.limited(64 * 1024 * 1024).decodeToString()
                } else {
                    require(filename.matches(name))
                    val bytes = zip.limited(minOf(budget, 12 * 1024 * 1024))
                    budget -= bytes.size
                    require(bytes.digest() == name.substringBefore('.'))
                    File(folder, name).writeBytes(bytes)
                }
            }
        }
        return requireNotNull(json)
    }
}

private fun sales(products: List<ProductWithDetails>) =
    listOf(listOf("المنتج", "القسم", "الوحدة", "سعر البيع ر.ي")) + products.flatMap { p ->
        p.units.map { listOf(p.product.name, p.product.category, it.unitName,
            it.manualSellingPrice?.toString() ?: "غير محدد") }
    }

fun pricePdf(stream: OutputStream, products: List<ProductWithDetails>) {
    val pdf = PdfDocument()
    try {
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; textAlign = Paint.Align.RIGHT }
        val rows = sales(products)
        rows.drop(1).chunked(32).forEachIndexed { index, part ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
            page.canvas.drawText("تسعيرة   •   قائمة البيع بالريال اليمني", 565f, 32f, pen)
            (listOf(rows.first()) + part).forEachIndexed { i, row ->
                pen.color = if (i == 0) 0xff097961.toInt() else 0xff172e49.toInt()
                row.forEachIndexed { col, text ->
                    val width = listOf(213, 105, 108, 100)[col]
                    val clipped = text.take(pen.breakText(text, true, width.toFloat(), null))
                    page.canvas.drawText(clipped, listOf(565f, 340f, 230f, 120f)[col], 65f + 23 * i, pen)
                }
            }
            pdf.finishPage(page)
        }
        pdf.writeTo(stream)
    } finally { pdf.close() }
}

fun priceExcel(stream: OutputStream, products: List<ProductWithDetails>) {
    ZipOutputStream(stream).use { zip ->
        fun entry(name: String, xml: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(xml.toByteArray())
        }
        val ns = "http://schemas.openxmlformats.org"
        val rel = "$ns/officeDocument/2006/relationships"
        val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml"
        entry("[Content_Types].xml", """<Types xmlns="$ns/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Override PartName="/xl/workbook.xml" ContentType="$mime.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="$mime.worksheet+xml"/></Types>""")
        fun relationship(type: String, target: String) = """<Relationships xmlns="$ns/package/2006/relationships"><Relationship Id="rId1" Type="$rel/$type" Target="$target"/></Relationships>"""
        entry("_rels/.rels", relationship("officeDocument", "xl/workbook.xml"))
        entry("xl/_rels/workbook.xml.rels", relationship("worksheet", "worksheets/sheet1.xml"))
        val main = "$ns/spreadsheetml/2006/main"
        entry("xl/workbook.xml", """<workbook xmlns="$main" xmlns:r="$rel"><sheets><sheet name="الأسعار" sheetId="1" r:id="rId1"/></sheets></workbook>""")
        entry("xl/worksheets/sheet1.xml", buildString {
            append("""<worksheet xmlns="$main"><sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews><cols><col min="1" max="4" width="32" customWidth="1"/></cols><sheetData>""")
            sales(products).forEach { row ->
                append("<row>")
                row.forEachIndexed { i, cell ->
                    if (i == 3 && cell.toDoubleOrNull() != null) append("<c><v>$cell</v></c>")
                    else append("""<c t="inlineStr"><is><t>""").append(android.text.TextUtils.htmlEncode(cell)).append("</t></is></c>")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        })
    }
}
