/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import com.agupta07505.smartisland.ui.glass.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.SwipeAction

// What each gesture does right now.

private data class GestureLine(val icon: ImageVector, val gesture: String, val result: String)

private data class GestureGroup(val title: String, val note: String?, val lines: List<GestureLine>)

@Composable
private fun actionText(id: String, default: SwipeAction, enabled: Boolean): String =
    if (!enabled) "خاموش (بالا خاموش شده)" else getSwipeActionTitle(SwipeAction.fromId(id, default))

@Composable
private fun gestureGroups(settings: SmartIslandSettings): List<GestureGroup> {
    val pill = settings.enablePillSwipeActions
    val card = settings.enableSwipeActions
    val longPress = SwipeAction.fromId(settings.longPressAction, SwipeAction.TogglePill)
    val longPressTitle = getSwipeActionTitle(longPress)
    val longPressText = if (settings.enableAppShortcuts) {
        "روی یک نشان: برنامه‌های اجرای سریع شما را باز می‌کند (پنجره اجرای سریع را در پایین ببینید). در نوار میانی: $longPressTitle. " +
            "اگر نوار میانی از بریدگی دوربین خالی باشد، نگه‌داشتن در هر جای جزیره برنامه‌ها را باز می‌کند. در حالت افقی جزیره همیشه آن‌ها را باز می‌کند."
    } else {
        "$longPressTitle، در هر جای جزیره."
    }
    return listOf(
        GestureGroup(
            title = "جزیره بسته (قرص)",
            note = "سه ناحیه لمسی: نشان سمت چپ، نوار میانی بدون نشان روی محل دوربین، و نشان یا مقدار سمت راست. سوایپ‌ها از انگشت شما پیروی می‌کنند. پیش از رها کردن، به عقب بکشید تا لغو شود.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی یک نشان (چپ یا راست)", "آن رویداد را باز می‌کند. روی جزیره خودمخفی، جزیره را برمی‌گرداند."),
                GestureLine(
                    Icons.Rounded.TouchApp, "ضربه روی نوار میانی",
                    "عمودی، با کارت‌هایی روی جزیره: همه کارت‌ها را یک‌جا کنار می‌گذارد (بستن با رد شدن از اولین مرحله). " +
                        "وقتی فقط یک ویجت بیکار یا چیزی روی جزیره نیست: کارت‌هایی که مهلت بیکاری کنار گذاشته را برمی‌گرداند، اگر وجود داشته باشند. " +
                        "افقی: جزیره روی دوربین نیست، پس کل جزیره باز می‌شود."
                ),
                GestureLine(Icons.Rounded.Swipe, "سوایپ چپ", actionText(settings.pillSwipeLeftAction, SwipeAction.PreviousNotification, pill)),
                GestureLine(Icons.Rounded.Swipe, "سوایپ راست", actionText(settings.pillSwipeRightAction, SwipeAction.NextNotification, pill)),
                GestureLine(Icons.Rounded.ArrowUpward, "سوایپ بالا", actionText(settings.pillSwipeUpAction, SwipeAction.DismissCurrent, pill)),
                GestureLine(Icons.Rounded.ArrowDownward, "سوایپ پایین", "جزیره را باز می‌کند (ثابت، قابل تغییر نیست)."),
                GestureLine(Icons.Rounded.TouchApp, "نگه‌داشتن", longPressText),
            )
        ),
        GestureGroup(
            title = "بریدگی دوربین",
            note = "جایی که نوار میانی جزیره به بریدگی واقعی دوربین نمی‌رسد، بریدگی بیرون جزیره می‌نشیند و ناحیه لمسی خودش را دارد (دست‌کم به اندازه انگشت). اگر نوار بریدگی را بپوشاند، قواعد نوار بالا اعمال می‌شود. حالت بریدگی بالای صفحه هم پوشاندن حساب می‌شود: جزیره همان بریدگی است.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی بریدگی دوربین", "هیچ. فقط نگه‌داشتن آنجا مدیریت می‌شود، پس ضربه سرگردان روی بریدگی هرگز چیزی را باز یا بسته نمی‌کند."),
                GestureLine(Icons.Rounded.TouchApp, "نگه‌داشتن بریدگی دوربین", "$longPressTitle. هرگز برنامه‌های اجرای سریع را باز نمی‌کند؛ آن مخصوص نگه‌داشتن خود جزیره است."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه یا نگه‌داشتن نوار میانی (بریدگی پوشیده)", "مثل نوار میانی بالا: ضربه کارت‌ها را کنار می‌گذارد، نگه‌داشتن $longPressTitle را اجرا می‌کند، و نشان‌های دو طرف برنامه‌ها را باز می‌کنند."),
            )
        ),
        GestureGroup(
            title = "جزیره دوم و سوم",
            note = "جزیره‌های کوچک‌تر کنار جزیره اصلی که رویدادهای دیگر را نشان می‌دهند. در حالت باز، جزیره دوم روی محل دوربین می‌نشیند.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی جزیره دوم", "آن رویداد را به جزیره اصلی می‌آورد و اگر جزیره بسته بود بازش می‌کند."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی جزیره دوم، در حالت باز، وقتی کارت خواهر دارد", "سه خط را نشان می‌دهد و فهرست کارت‌های دیگر آن برنامه را باز می‌کند. ضربه دوم فهرست را می‌بندد."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی جزیره سوم", "به آن رویداد سوئیچ می‌کند و اگر جزیره بسته بود بازش می‌کند."),
                GestureLine(Icons.Rounded.TouchApp, "افقی: جزیره کنار کارت باز", "ضربه به کارت ذخیره‌شده دیگر سوئیچ می‌کند. سوایپ‌ها و نگه‌داشتن را مثل جزیره اصلی می‌پذیرد."),
            )
        ),
        GestureGroup(
            title = "دایره بیکار",
            note = "دایره کوچکی که وقتی کارتی نیست می‌ماند، بیشتر در حالت افقی دیده می‌شود. در حالت عمودی دایره جداگانه‌ای نیست: نوار میانی جزیره کار آن را انجام می‌دهد.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه", "کارت‌هایی را که مهلت بیکاری کنار گذاشته بود برمی‌گرداند. در حالت افقی، وقتی کارتی روی جزیره است، دایره به‌عنوان یک کنترل کوچک می‌ماند: یک ضربه همه کارت‌ها را یک‌جا کنار می‌گذارد، دایره باد می‌کند و سپس فرو می‌نشیند."),
                GestureLine(Icons.Rounded.TouchApp, "نگه‌داشتن", "$longPressTitle (به‌طور پیش‌فرض جزیره را پنهان یا نمایان می‌کند). هرگز برنامه‌های اجرای سریع را باز نمی‌کند."),
            )
        ),
        GestureGroup(
            title = "ویجت‌های بیکار (ساعت، آب‌وهوا و بقیه)",
            note = "وقتی کارتی نیست، روی جزیره نمایش داده می‌شود.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی نشان یا مقدار", "جزیره را به جزیره کوچک ویجت بزرگ می‌کند. برای بستن دوباره ضربه بزنید."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی نوار میانی", "کارت‌های ذخیره‌شده را برمی‌گرداند، اگر وجود داشته باشند؛ وگرنه هیچ."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه بیرون جزیره ویجت", "آن را می‌بندد. ضربه‌ها روی خود جزیره روی آن می‌مانند."),
                GestureLine(Icons.Rounded.Swipe, "سوایپ جزیره ویجت", "حتی وقتی سوایپ‌های جزیره خاموش باشند کار می‌کند. دایره گرد کوچک رفتار خودش را حفظ می‌کند."),
            )
        ),
        GestureGroup(
            title = "جزیره پنهان",
            note = "پس از آن‌که نگه‌داشتن پنهانش می‌کند، یا وقتی پنهان‌سازی خودکار آن را کنار گذاشته. جای آن قابل لمس می‌ماند.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی جای آن", "خودمخفی: جزیره را برمی‌گرداند. بیکار با کارت‌های کنارگذاشته: آن‌ها را برمی‌گرداند. کارت روی جزیره: باز می‌شود."),
            )
        ),
        GestureGroup(
            title = "کارت بازشده",
            note = "هر جای کارت باز را لمس کنید.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی کارت", "برنامه‌ای که کارت از آن آمده را باز می‌کند."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی میانه لبه بالا", "عمودی: آنجا محل دوربین است. جزیره را با ادغام جزیره دوم می‌بندد، سپس کارت‌ها را کنار می‌گذارد. نگه‌داشتن آنجا $longPressTitle را اجرا می‌کند. نشان‌های دو طرف همچنان کارت‌ها را عوض می‌کنند."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه بیرون کارت", "چیزها را به ترتیب می‌بندد: ابتدا تصویر باز، سپس فهرست خواهر باز، و بعد جزیره به حالت قرص جمع می‌شود."),
                GestureLine(Icons.Rounded.ArrowUpward, "سوایپ بالا", actionText(settings.swipeUpAction, SwipeAction.DismissCurrent, card) + ". داخل کارتی با چند مرحله، ابتدا یک مرحله عقب می‌رود."),
                GestureLine(Icons.Rounded.DeleteSweep, "نگه‌داشتن، سپس سوایپ بالا", actionText(settings.swipeHoldUpAction, SwipeAction.DismissAll, card) + ". حدود ۳۰۰ میلی‌ثانیه نگه دارید تا پالس را حس کنید، سپس سوایپ کنید."),
                GestureLine(Icons.Rounded.ArrowDownward, "سوایپ پایین", "متن بازشو، تصویر یا استیکر را وقتی کارت دارد باز می‌کند؛ وگرنه هیچ (ثابت)."),
                GestureLine(Icons.Rounded.Swipe, "سوایپ چپ", actionText(settings.swipeLeftAction, SwipeAction.None, card)),
                GestureLine(Icons.Rounded.Swipe, "سوایپ راست", actionText(settings.swipeRightAction, SwipeAction.None, card)),
                GestureLine(Icons.Rounded.ArrowDownward, "کشیدن دستگیره", "دستگیره لبه پایین کارت با کشیدن طولانی‌تر و آرام‌تر پنجره شناور را باز می‌کند (وقتی پنجره شناور روشن باشد)."),
            )
        ),
        GestureGroup(
            title = "مراحل کارت: متن بلند، تصاویر، استیکرها",
            note = "مرحله به مرحله: متن، پیش‌نمایش (آخرین متن و آخرین تصویر)، خواننده (همه متن و بندانگشتی‌ها)، سپس تصویر. استیکرها مرحله ندارند. در این مراحل سوایپ‌های عادی خاموش‌اند.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی فلش", "مرحله بعد را باز می‌کند. فلش کنار بندانگشتی آن تصویر را در اندازه کامل باز می‌کند."),
                GestureLine(Icons.Rounded.ArrowDownward, "سوایپ پایین", "یک مرحله عمیق‌تر. جزیره از انگشت شما پیروی می‌کند و وقتی از نیمه گذشتید مرحله را تمام می‌کند."),
                GestureLine(Icons.Rounded.ArrowUpward, "سوایپ بالا", "یک مرحله عقب، و هرگز کارت را رد نمی‌کند. جزیره سر جایش می‌ماند."),
                GestureLine(Icons.Rounded.Swipe, "سوایپ چپ یا راست", "هیچ، و به‌جای ضربه هم اشتباه گرفته نمی‌شود."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی یک تصویر در انتخابگر", "آن را باز می‌کند. با دو تصویر یا بیشتر، ضربه‌های خود انتخابگر پیش خودش می‌مانند؛ ضربه کارت آنجا برنامه را باز نمی‌کند."),
                GestureLine(Icons.Rounded.ArrowUpward, "اسکرول متن خواننده", "کشیدنی که متن مصرف می‌کند مال خودش است و چیز دیگری را فعال نمی‌کند. متوقف کردن خواننده در حال پرتاب با یک لمس هرگز ضربه حساب نمی‌شود."),
            )
        ),
        GestureGroup(
            title = "فهرست خواهر (کارت‌های همان برنامه)",
            note = "با جزیره دوم باز می‌شود وقتی کارت خواهر دارد.",
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی یک ردیف", "آن کارت را نشان می‌دهد."),
                GestureLine(Icons.Rounded.Swipe, "کشیدن روی ردیف‌ها", "فهرست را اسکرول می‌کند. کشیدنی که روی سرصفحه آن شروع شود سوایپ جزیره است."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه دوباره روی جزیره دوم، یا بیرون", "فهرست را می‌بندد."),
            )
        ),
        GestureGroup(
            title = "پنجره اجرای سریع",
            note = "با نگه‌داشتن بالا باز می‌شود (میان‌برهای برنامه باید روشن باشد). وقتی کارتی روی جزیره نیست، هر کشیدنی در آن متعلق به پنجره است.",
            lines = listOf(
                GestureLine(Icons.Rounded.ArrowUpward, "سوایپ بالا یا پایین", "بین برنامه‌ها و صفحه ابزارها سوئیچ می‌کند و حلقه می‌زند."),
                GestureLine(Icons.Rounded.Swipe, "سوایپ چپ یا راست", "بین برنامه‌ها و اخیرها سوئیچ می‌کند (وقتی اخیرها روشن باشد)."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی یک برنامه", "آن را تمام‌صفحه باز می‌کند."),
                GestureLine(Icons.Rounded.TouchApp, "نگه‌داشتن یک برنامه", "اطلاعات برنامه، پنجره شناور یا صفحه تقسیم. برای جابه‌جایی به کشیدن ادامه دهید یا آن را روی برنامه دیگری رها کنید تا پوشه بسازید."),
                GestureLine(Icons.Rounded.TouchApp, "ضربه بیرون", "پنجره را می‌بندد."),
            )
        ),
        GestureGroup(
            title = "صفحه ابزارها",
            note = null,
            lines = listOf(
                GestureLine(Icons.Rounded.TouchApp, "ضربه روی یک کاشی", "آن را اجرا می‌کند: چراغ‌قوه، Wi-Fi، تایمر، کرنومتر و بقیه. تایمر ابتدا یک مدت می‌پرسد."),
                GestureLine(Icons.Rounded.ArrowUpward, "سوایپ روی لبه ویجت اسکرول‌شونده", "ویجتی که بالا و پایین اسکرول می‌شود سوایپ‌های خودش را حفظ می‌کند، پس برای بازگشت به صفحه برنامه‌ها از نوار باریک لبه چپ یا راست آن استفاده کنید."),
            )
        ),
    )
}

/** The full list of gestures, grouped by where they happen. Shows the actions as they are set right now. */
@Composable
fun GestureReferenceCard(settings: SmartIslandSettings) {
    val groups = gestureGroups(settings)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.Gesture, size = 36)
                Column {
                    Text("همه حرکات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "هر لمس همین حالا چه می‌کند. عمل‌ها را در کارت‌های بالا تغییر دهید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            groups.forEachIndexed { index, group ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Text(group.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                group.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                group.lines.forEach { line ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(line.icon, size = 30)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.gesture, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(line.result, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size((size * 0.55f).dp))
    }
}

// The tour for new users: a few steps, one idea each, in the order a person meets them.

private data class TourStep(val icon: ImageVector, val title: String, val points: List<String>, val tip: String)

@Composable
private fun tourSteps(settings: SmartIslandSettings): List<TourStep> {
    val left = getSwipeActionTitle(SwipeAction.fromId(settings.pillSwipeLeftAction, SwipeAction.PreviousNotification))
    val right = getSwipeActionTitle(SwipeAction.fromId(settings.pillSwipeRightAction, SwipeAction.NextNotification))
    val up = getSwipeActionTitle(SwipeAction.fromId(settings.pillSwipeUpAction, SwipeAction.DismissCurrent))
    val cardUp = getSwipeActionTitle(SwipeAction.fromId(settings.swipeUpAction, SwipeAction.DismissCurrent))
    val cardHold = getSwipeActionTitle(SwipeAction.fromId(settings.swipeHoldUpAction, SwipeAction.DismissAll))
    return listOf(
        TourStep(
            Icons.Rounded.Gesture, "با جزیره خود آشنا شوید",
            listOf(
                "DiazLand دور بریدگی دوربین گوشی شما می‌نشیند و نشان می‌دهد چه خبر است: تماس‌ها، موسیقی، تایمرها، شارژ، دانلودها و اعلان‌ها.",
                "کوچک شروع می‌شود، به‌شکل قرص. بقیه چیزها با یک لمس از آن باز می‌شوند.",
                "برای کار کردن به چند مجوز نیاز دارد. صفحه مجوزها در برنامه شما را از آن‌ها عبور می‌دهد."
            ),
            "هنوز کارتی نیست؟ موسیقی پخش کنید یا تایمری شروع کنید تا جزیره آن را نشان دهد."
        ),
        TourStep(
            Icons.Rounded.TouchApp, "برای باز کردن ضربه بزنید",
            listOf(
                "یک بار روی نشانی روی جزیره ضربه بزنید تا به کارت کامل با دکمه‌هایش باز شود.",
                "روی میانه خالی جزیره، روی محل دوربین، ضربه بزنید تا کارت‌ها کنار گذاشته شوند. در حالت باز، همین نقطه در بالا جزیره را می‌بندد.",
                "روی کارت ضربه بزنید تا برنامه‌ای که از آن آمده باز شود.",
                "هر جای بیرون کارت را ضربه بزنید تا دوباره بسته شود.",
                "روی جزیره کوچک‌تر کنار جزیره اصلی ضربه بزنید تا آن رویداد جلو بیاید."
            ),
            "روی جزیره پنهان، یک ضربه آن را برمی‌گرداند. ضربه روی خود بریدگی خالی دوربین هیچ کاری نمی‌کند."
        ),
        TourStep(
            Icons.Rounded.Swipe, "جزیره را سوایپ کنید",
            listOf(
                "سوایپ چپ: $left.",
                "سوایپ راست: $right.",
                "سوایپ بالا: $up.",
                "سوایپ پایین: جزیره را باز می‌کند."
            ),
            "جزیره از انگشت شما پیروی می‌کند. اگر وسط راه نظرش عوض شد، به عقب بکشید تا لغو شود."
        ),
        TourStep(
            Icons.Rounded.TouchApp, "نگه‌داشتن",
            listOf(
                if (settings.enableAppShortcuts) {
                    "جزیره را نگه دارید تا برنامه‌های اجرای سریع باز شوند. محبوب‌هایتان را در میان‌برهای برنامه سنجاق کنید."
                } else {
                    "جزیره را نگه دارید تا پنهان یا نمایان شود."
                },
                "خود بریدگی دوربین را وقتی بیرون جزیره است، یا نوار میانی را نگه دارید: عمل نگه‌داشتن عادی، پس به‌طور پیش‌فرض پنهان یا نمایان.",
                "روی دایره کوچک بیکار، نگه‌داشتن جزیره را پنهان یا نمایان می‌کند."
            ),
            "پنهان/نمایان روی جزیره را ترجیح می‌دهید؟ میان‌برهای برنامه را خاموش کنید، یا عمل نگه‌داشتن را تغییر دهید."
        ),
        TourStep(
            Icons.Rounded.ArrowUpward, "روی کارت باز",
            listOf(
                "سوایپ بالا: $cardUp.",
                "یک لحظه نگه دارید تا پالس را حس کنید، سپس سوایپ بالا: $cardHold.",
                "سوایپ پایین متن بلند، تصاویر و استیکرها را وقتی کارت دارد باز می‌کند، یکی‌یکی. سوایپ بالا یک مرحله عقب می‌رود.",
                "دستگیره لبه پایین کارت را بکشید تا برنامه در پنجره شناور باز شود."
            ),
            "دکمه‌های روی کارت مال خود برنامه‌اند، پس پاسخ، مکث یا توقف دقیقاً مثل پنل اعلان کار می‌کنند."
        ),
        TourStep(
            Icons.Rounded.Apps, "اجرای سریع و ابزارها",
            listOf(
                "در پنجره اجرای سریع، برای سوئیچ بین برنامه‌ها و صفحه ابزارها بالا یا پایین سوایپ کنید.",
                "وقتی اخیرها روشن است، برای آن چپ یا راست سوایپ کنید.",
                "ابزارها کاشی‌های یک‌ضربه‌ای‌اند: چراغ‌قوه، Wi-Fi، تایمر، کرنومتر، اسکرین‌شات و بیشتر. می‌توانید ویجت هم اضافه کنید.",
                "ویجتی که بالا و پایین اسکرول می‌شود، در هر طرف یک نوار باریک لبه دارد که به برنامه‌ها برمی‌گردد."
            ),
            "شبکه را در میان‌برهای برنامه ویرایش کنید."
        ),
        TourStep(
            Icons.Rounded.Tune, "آن را مال خودتان کنید",
            listOf(
                "هر عمل سوایپ را می‌توان در صفحه حرکات تغییر داد یا خاموش کرد.",
                "خیلی تند یا خیلی کند؟ حساسیت حرکات را روی کم، عادی یا زیاد بگذارید.",
                "شدت لرزش، سرعت انیمیشن و رنگ‌ها هم در تنظیمات هستند."
            ),
            "می‌توانید هر وقت از بالای صفحه حرکات این تور را دوباره باز کنید."
        ),
    )
}

/**
 * The new-user tour: a dialog of steps with Back / Next. Reached from the welcome dialog and from the top of the
 * Gestures screen. [onFinish] is called by Done, by Skip and by tapping outside.
 */
@Composable
fun NewUserTour(settings: SmartIslandSettings, onFinish: () -> Unit) {
    val steps = tourSteps(settings)
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index.coerceIn(0, steps.lastIndex)]
    val last = index >= steps.lastIndex
    Dialog(onDismissRequest = onFinish, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(12.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "مرحله ${index + 1} از ${steps.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!last) TextButton(onClick = onFinish) { Text("رد کردن") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.indices.forEach { i ->
                        Box(
                            Modifier
                                .height(4.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (i <= index) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(step.icon, size = 48)
                    Text(step.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    step.points.forEach { point ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Box(
                                Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(point, style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(step.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (index > 0) {
                        TextButton(onClick = { index -= 1 }) { Text("بازگشت") }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { if (last) onFinish() else index += 1 }, shape = RoundedCornerShape(14.dp)) {
                        Text(if (last) "انجام شد" else "بعدی", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** The card at the top of the Gestures screen that opens the tour. */
@Composable
fun NewUserTourCard(onStart: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onStart),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(Icons.Rounded.Lightbulb, size = 40)
            Column(modifier = Modifier.weight(1f)) {
                Text("تازه با DiazLand آشنا شدید؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "یک تور یک‌دقیقه‌ای از حرکات بگیرید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("شروع", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
