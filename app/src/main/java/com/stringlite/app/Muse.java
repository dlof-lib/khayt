package com.stringlite.app;

import java.util.Calendar;

/** Something to start from when the page is empty. */
final class Muse {
    private static final String[] PROMPTS = {
            "صوت من طفولتك ما زلت تسمعه", "رسالة إلى نفسك قبل عشر سنين", "كتاب غيّر رأيك في أمر",
            "مكان لا يعرفه أحد غيرك", "شيء تعلمته من خطأ", "وصف صباحك دون ذكر الشمس",
            "نصيحة لم تأخذ بها", "رائحة تعيدك إلى بيت قديم", "سؤال لا تجد له جوابا",
            "شخص غريب ساعدك", "عادة صغيرة حسّنت يومك", "ما الذي تودّ أن يتغير في مدينتك",
            "قصة من ست جمل", "بيت شعر عن الانتظار", "آخر مرة دهشت فيها",
            "مهنة تتمنى لو جربتها", "كلمة تحبها ولماذا", "يوم مطير"};
    static final String[] TAGS = {"#شعر", "#قصة", "#مقال", "#خاطرة", "#اقتباس", "#كتب", "#تقنية", "#برمجة",
            "#تاريخ", "#علوم", "#تصميم", "#سؤال"};

    /** The same idea all day; each further press moves to the next. */
    static String prompt(int further) {
        return PROMPTS[(Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + further) % PROMPTS.length];
    }
}
