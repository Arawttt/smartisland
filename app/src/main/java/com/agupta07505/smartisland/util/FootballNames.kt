/*
 * DiazLand — a fork of Smart Island (SmartIsland) by Animesh Gupta.
 * Upstream: https://github.com/Animesh-Gupta/SmartIsland — GNU GPL v3.0, see the project LICENSE.
 * Football additions (live score card, goal celebration, player cards) © DiazLand.
 */

package com.agupta07505.smartisland.util

import java.text.Normalizer

/**
 * Persian names for the players of the four clubs this build follows (plus the scorers you meet most often in their
 * leagues). ESPN sends Latin names, and a half-translated card reads worse than a Latin one, so the rule is: known
 * name → Persian, anything else → the Latin name untouched.
 *
 * Keys are the output of [FootballNames.normalize], so accents, dots and case never have to be repeated here.
 */
object FootballNames {

    /** Turns "Vinícius Júnior" into "vinicius junior" so lookups and keys match however the feed spells a name. */
    fun normalize(value: String): String {
        if (value.isBlank()) return ""
        val stripped = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
        return stripped
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    /** The Persian name for a Latin one, or null when we do not know it. */
    fun persian(latin: String): String? = NAMES[normalize(latin)]

    /** Persian when we know it, otherwise the Latin name as the feed spelled it. */
    fun display(latin: String): String {
        val clean = latin.trim()
        if (clean.isBlank()) return ""
        return NAMES[normalize(clean)] ?: clean
    }

    /** Short club name in Persian, used where the full one does not fit. */
    fun shortClub(name: String): String = when (normalize(name)) {
        "real madrid" -> "رئال"
        "barcelona" -> "بارسا"
        "chelsea" -> "چلسی"
        "manchester city", "man city" -> "سیتی"
        else -> name
    }

    private val NAMES: Map<String, String> = buildMap {
        // ---- رئال مادرید ----
        put("thibaut courtois", "کورتوا")
        put("andriy lunin", "لونین")
        put("antonio rudiger", "رودیگر")
        put("denzel dumfries", "دومفریس")
        put("ferland mendy", "مندی")
        put("trent alexander arnold", "الکساندر-آرنولد")
        put("eder militao", "میلیتائو")
        put("ibrahima konate", "کوناته")
        put("marc cucurella", "کوکورلا")
        put("alvaro carreras", "کارراس")
        put("dean huijsen", "هویسن")
        put("raul asencio", "آسنسیو")
        put("bernardo silva", "برناردو سیلوا")
        put("federico valverde", "والورده")
        put("brahim diaz", "برایم دیاس")
        put("aurelien tchouameni", "چوآمینی")
        put("eduardo camavinga", "کاماوینگا")
        put("jude bellingham", "بلینگام")
        put("arda guler", "آردا گولر")
        put("kylian mbappe", "کیلیان امباپه")
        put("mbappe", "امباپه")
        put("vinicius junior", "وینیسیوس جونیور")
        put("vinicius jr", "وینیسیوس")
        put("vinicius", "وینیسیوس")
        put("rodrygo", "رودریگو")
        put("endrick", "اندریک")
        put("yan diomande", "یان دیومانده")

        // ---- بارسلونا ----
        put("wojciech szczesny", "شچسنی")
        put("dominik livakovic", "لیواکوویچ")
        put("joan garcia", "خوان گارسیا")
        put("eric garcia", "اریک گارسیا")
        put("joao cancelo", "کانسلو")
        put("andreas christensen", "کریستنسن")
        put("jules kounde", "کونده")
        put("alejandro balde", "بالده")
        put("pau cubarsi", "کوبارسی")
        put("frenkie de jong", "دی یونگ")
        put("dani olmo", "دنی اولمو")
        put("rodri", "رودری")
        put("pedri", "پدری")
        put("gavi", "گاوی")
        put("fermin lopez", "فرمین لوپس")
        put("raphinha", "رافینیا")
        put("anthony gordon", "آنتونی گوردون")
        put("karim adeyemi", "آدییمی")
        put("roony bardghji", "باردگجی")
        put("lamine yamal", "لامین یامال")
        put("yamal", "یامال")
        put("gabriel jesus", "گابریل ژسوس")

        // ---- چلسی ----
        put("emiliano martinez", "امیلیانو مارتینس")
        put("reece james", "ریس جیمز")
        put("maxence lacroix", "لاکروا")
        put("wesley fofana", "فوفانا")
        put("levi colwill", "کولویل")
        put("malo gusto", "گوستو")
        put("jorrel hato", "هاتو")
        put("jordan henderson", "هندرسون")
        put("morgan rogers", "مورگان راجرز")
        put("moises caicedo", "کایسدو")
        put("cole palmer", "کول پالمر")
        put("palmer", "پالمر")
        put("romeo lavia", "لویا")
        put("valentin barco", "بارکو")
        put("geovany quenda", "کوندا")
        put("danny welbeck", "ولبک")
        put("pedro neto", "پدرو نتو")
        put("joao pedro", "ژائو پدرو")
        put("emmanuel emegha", "امگا")
        put("jamie gittens", "گیتنز")
        put("estevao", "استواو")

        // ---- منچستر سیتی ----
        put("geronimo rulli", "رولی")
        put("gianluigi donnarumma", "دوناروما")
        put("ruben dias", "روبن دیاس")
        put("marc guehi", "گوهی")
        put("rayan ait nouri", "آیت-نوری")
        put("josko gvardiol", "گواردیول")
        put("rico lewis", "ریکو لوئیس")
        put("nico o reilly", "اوریلی")
        put("vitor reis", "ویتور ریس")
        put("abdukodir khusanov", "خوسانوف")
        put("mateo kovacic", "کواچیچ")
        put("elliot anderson", "الیوت اندرسون")
        put("phil foden", "فودن")
        put("enzo fernandez", "انزو فرناندز")
        put("rayan cherki", "چرکی")
        put("matheus nunes", "ماتئوس نونس")
        put("ayyoub bouaddi", "بوعدی")
        put("erling haaland", "هالند")
        put("haaland", "هالند")
        put("iliman ndiaye", "اندیایه")
        put("antoine semenyo", "سمنیو")
        put("jeremy doku", "دوکو")

        // ---- ستاره‌هایی که در لیگ این چهار تیم زیاد گل می‌زنند ----
        put("mohamed salah", "صلاح")
        put("bukayo saka", "ساکا")
        put("alexander isak", "ایساک")
        put("ollie watkins", "واتکینز")
        put("marcus rashford", "رشفورد")
        put("bruno fernandes", "برونو فرناندز")
        put("kevin de bruyne", "دی بروین")
        put("son heung min", "سون هیونگ-مین")
        put("cody gakpo", "خاکپو")
        put("luis diaz", "لوئیس دیاس")
        put("darwin nunez", "داروین نونیس")
        put("kai havertz", "هاورتز")
        put("martin odegaard", "اودگارد")
        put("gabriel martinelli", "مارتینلی")
        put("nicolas jackson", "نیکلاس جکسون")
        put("christopher nkunku", "انکانکو")
        put("julian alvarez", "خولیان آلوارس")
        put("antoine griezmann", "گریزمان")
        put("robert lewandowski", "لواندوفسکی")
        put("alvaro morata", "موراتا")
        put("alexander sorloth", "سورلوث")
        put("mikel oyarzabal", "اویارسابال")
        put("nico williams", "نیکو ویلیامز")
        put("inaki williams", "ایناکی ویلیامز")
        put("takefusa kubo", "کوبو")
        put("arda guler", "آردا گولر")
        put("federico chiesa", "کیزا")
        put("lautaro martinez", "لاتارو مارتینس")
        put("marcus thuram", "تورام")
        put("rafael leao", "لئائو")
        put("romelu lukaku", "لوکاکو")
        put("harry kane", "کین")
        put("jamal musiala", "موسیالا")
        put("florian wirtz", "ویرتز")
        put("serge gnabry", "گنابری")
        put("victor osimhen", "اوسیمن")
        put("khvicha kvaratskhelia", "کواراتسخلیا")
    }
}
