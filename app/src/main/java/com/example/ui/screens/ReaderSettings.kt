package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ai.*
import com.example.ui.TaseerahViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ReaderSettings(vm: TaseerahViewModel) {
    val active by vm.aiTarget.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf(active?.provider ?: Provider.GEMINI) }
    var model by remember { mutableStateOf(active?.model ?: provider.models.first()) }
    var secret by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reuse = secret.isBlank() && active?.provider == provider
    fun run(action: String) {
        if (busy) return
        if (action != "delete") {
            if (!provider.valid(model.trim())) { status = "راجع اسم النموذج، وأدخل في OpenRouter اسم الجهة/النموذج."; return }
            if (!reuse && !validSecret(provider, secret.trim())) { status = "أدخل مفتاح API الخاص بالمزوّد المختار."; return }
        }
        busy = true
        status = "جارٍ التنفيذ…"
        scope.launch {
            try {
                if (action == "delete") {
                    vm.removeReader()
                    secret = ""
                    status = "حُذف المفتاح من هذا الجهاز."
                } else {
                    vm.saveReader(AiTarget(provider,model.trim()),secret.trim(),action == "test")
                    if (action == "save") secret = ""
                    status = if (action == "test") "نجح الاختبار النصي. اختبر صورة وهمية للتحقق من الرؤية." else "تم حفظ الإعدادات."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = (e as? ReaderError)?.notice ?: "تعذّر استخدام المفتاح. أعد إدخاله وتحقق من حماية الجهاز."
            } finally { busy = false }
        }
    }
    Text(active?.title ?: if (com.example.BuildConfig.AI_PILOT) "الإدخال اليدوي متاح • لا يوجد مفتاح" else "المسار الافتراضي • Firebase AI")
    TextButton({ expanded = !expanded; secret = ""; status = "" }, enabled = !busy, modifier = Modifier.testTag("ai_config")) {
        Text(if (expanded) "إغلاق" else "إعداد المزوّد ومفتاح API")
    }
    if (!expanded) return
    val activity = androidx.activity.compose.LocalActivity.current
    DisposableEffect(activity) {
        val window = activity?.window
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        val alreadySecure = ((window?.attributes?.flags ?: 0) and flag) != 0
        window?.addFlags(flag)
        onDispose { if (!alreadySecure) window?.clearFlags(flag) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Provider.entries.forEach { item ->
            FilterChip(provider == item, {
                if (provider != item) {
                    provider = item
                    model = active?.takeIf { it.provider == item }?.model ?: item.models.first()
                    secret = ""
                    status = ""
                }
            }, { Text(item.label) }, enabled = !busy, modifier = Modifier.testTag("provider_${item.name}"))
        }
        if (provider == Provider.ROUTER) Text("يمر الملف عبر OpenRouter إلى مزوّد النموذج وقد يستخدم خدمة لمعالجة PDF.")
        Text("اختر نموذجًا يدعم الصور أو أدخل معرّفه. تختلف إتاحة النماذج حسب الحساب.")
        provider.models.forEach { id ->
            SuggestionChip({ model = id; status = "" }, { Text(id) }, enabled = !busy)
        }
        OutlinedTextField(model, { model = it.take(165); status = "" }, singleLine = true, enabled = !busy,
            modifier = Modifier.fillMaxWidth().testTag("ai_model"), label = { Text("معرّف النموذج") })
        OutlinedTextField(secret, { secret = it.trim(); status = "" }, singleLine = true, enabled = !busy,
            modifier = Modifier.fillMaxWidth().testTag("ai_key"), label = { Text(if (reuse) "مفتاح محفوظ • اتركه فارغًا للاحتفاظ به" else "مفتاح API") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Text("المفتاح مشفّر على الجهاز. حفظ مزوّد جديد يستبدل السابق. الاختبار يرسل نصًا قصيرًا فقط وقد يستهلك رصيد API.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ run("test") }, enabled = !busy) { Text("اختبار الاتصال") }
            Button({ run("save") }, enabled = !busy) { Text("حفظ") }
        }
        if (status.isNotEmpty()) Text(status)
        if (active != null) TextButton({ confirm = true }, enabled = !busy) { Text("حذف المفتاح المحفوظ") }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("حذف المفتاح من هذا الجهاز؟") },
        text = { Text("لن يُلغى المفتاح لدى المزوّد.") },
        confirmButton = { TextButton({ confirm = false; run("delete") }) { Text("حذف") } },
        dismissButton = { TextButton({ confirm = false }) { Text("إلغاء") } })
}
