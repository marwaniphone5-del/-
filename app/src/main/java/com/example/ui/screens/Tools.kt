package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.domain.PricingEngine.formatNumber as num
import com.example.ui.*
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.*

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.text.selection.SelectionContainer
import com.example.data.local.*
import kotlinx.coroutines.*

@Composable
fun SyncPanel(sync: SalesSync, state: SyncState, owner: Boolean) {
    var id by remember { mutableStateOf("") }
    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.device.isBlank()) Button(sync::connect) { Text("إظهار معرّف هذا الجهاز") }
        else {
            SelectionContainer { Text("معرّف الجهاز\n${state.device}") }
            if (owner) {
                Text("أدخل معرّف جهاز البائع واسمح له ثم أعطه معرّفك. فعّل النشر لإرسال الأسعار المعتمدة تلقائياً.")
                Field("معرّف البائع", id) { id = it.trim() }
                Row {
                    TextButton({ sync.allow(id, true) }) { Text("سماح") }
                    TextButton({ sync.allow(id, false) }) { Text("إلغاء الوصول") }
                }
                if (state.owner.isEmpty()) Button({ sync.toggle(!state.published) }) {
                    Text(if (state.published) "إيقاف التحديثات" else "تفعيل نشر أسعار البيع")
                } else Text("هذا الجهاز يتلقى أسعارًا من مالك آخر")
            } else {
                Text("أرسل معرّفك للمالك ثم أدخل معرّفه بعد منحك الإذن.")
                Field("معرّف المالك", id) { id = it.trim() }
                Button({ sync.follow(id) }, enabled = id.isNotBlank() && !state.published) { Text("ربط") }
                if (state.owner.isNotBlank()) TextButton({ sync.follow("") }) { Text("إلغاء الربط") }
            }
        }
        Text(state.status)
    }
}

@Composable
fun ExportPanel(vm: TaseerahViewModel, state: TaseerahUiState, notify: (String) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var incoming by remember { mutableStateOf<String?>(null) }
    fun execute(block: suspend () -> Unit) {
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { block() } }.isSuccess
            notify(if (ok) "اكتملت قراءة أو كتابة الملف" else "تعذّر التعامل مع الملف")
        }
    }
    val backup = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        if (uri != null) execute { resolver.openOutputStream(uri)!!.use { vm.files.backup(it, vm.backup()) } }
    }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) execute { incoming = resolver.openInputStream(uri)!!.use(vm.files::restore) }
    }
    val pdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        if (uri != null) execute { resolver.openOutputStream(uri)!!.use { pricePdf(it, state.allProducts) } }
    }
    val excel = rememberLauncherForActivityResult(CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) execute { resolver.openOutputStream(uri)!!.use { priceExcel(it, state.allProducts) } }
    }
    Text("تُحفظ نسخة محلية قبل كل تعديل. ملف ZIP غير مشفّر ويحتوي على التكاليف والفواتير ومرفقاتها. احفظه في مكان خاص ومشفّر.")
    Button({ backup.launch("Taseerah.zip") }) { Text("حفظ نسخة شاملة") }
    OutlinedButton({ restore.launch(arrayOf("application/zip", "application/json", "application/octet-stream")) }) { Text("استعادة من ملف") }
    TextButton({ execute { incoming = vm.files.snapshot.readFully().decodeToString() } }) { Text("استعادة النسخة التلقائية السابقة") }
    Title("تصدير أسعار البيع باليمني")
    Row {
        OutlinedButton({ excel.launch("Prices.xlsx") }) { Text("Excel") }
        OutlinedButton({ pdf.launch("Prices.pdf") }) { Text("PDF") }
    }
    incoming?.let { data ->
        AlertDialog(onDismissRequest = { incoming = null }, title = { Text("استبدال بيانات المحل بالنسخة المحددة؟") },
            text = { Text("ستُستبدل المنتجات والتجار والفواتير. لن يتغير رمز هذا الجهاز. تأكد من مصدر الملف واحتفظ بنسخة قبل المتابعة.") },
            confirmButton = { Button({ vm.restore(data); incoming = null }) { Text("استعادة") } },
            dismissButton = { TextButton({ incoming = null }) { Text("إلغاء") } })
    }
}
