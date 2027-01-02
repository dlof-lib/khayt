package com.stringlite.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AlignmentSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.QuoteSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Long writing. The words stay plain text; a mark at the start of a line says what the line is:
 * "◆ " a heading, "◇ " a smaller heading, "❝ " a quotation, "✦ ✦ ✦" a break.
 */
final class Article {
    /** The places in the text where headings start. */
    static List<Integer> headings(CharSequence text) {
        String s = text.toString();
        List<Integer> found = new ArrayList<>();
        for (int at = 0; at < s.length(); ) {
            if (s.startsWith("◆ ", at) || s.startsWith("◇ ", at)) found.add(at);
            int end = s.indexOf('\n', at);
            at = end < 0 ? s.length() : end + 1;
        }
        return found;
    }

    /** The heading on the line that starts here, without its mark. */
    static String title(CharSequence text, int at) {
        String s = text.toString();
        int end = s.indexOf('\n', at);
        String line = s.substring(at + 2, end < 0 ? s.length() : end).trim();
        return (s.charAt(at) == '◇' ? "    " : "") + line;
    }

    static boolean is(String text) {
        return text.length() > 600 || !headings(text).isEmpty() || Poem.is(text);
    }

    static int minutes(String text) {
        return Math.max(1, (TextTidy.words(text) + 179) / 180);
    }

    /** Gives marked lines their look. No letter is added or removed, so links keep their places. */
    static void style(Spannable s) {
        String all = s.toString();
        for (int at = 0; at < all.length(); ) {
            int end = all.indexOf('\n', at);
            if (end < 0) end = all.length();
            String line = all.substring(at, end);
            if (line.startsWith("◆ ") || line.startsWith("◇ ")) {
                span(s, new StyleSpan(Typeface.BOLD), at, end);
                span(s, new RelativeSizeSpan(line.charAt(0) == '◆' ? 1.3f : 1.12f), at, end);
                span(s, new ForegroundColorSpan(Ui.ACCENT), at, at + 1);
            } else if (line.startsWith("❝ ")) {
                span(s, new QuoteSpan(Ui.ACCENT), at, end);
                span(s, new ForegroundColorSpan(0xFF7D735F), at, end);
            } else if (line.trim().equals("✦ ✦ ✦")) {
                span(s, new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER), at, end);
                span(s, new ForegroundColorSpan(0xFFB0A790), at, end);
            }
            at = end + 1;
        }
    }

    /**
     * The text as it is shown: marked lines dressed, and each verse on two lines, the first half
     * at the start and the second at the far side. Links keep their places as the text moves.
     */
    static SpannableStringBuilder shape(CharSequence raw) {
        SpannableStringBuilder s = new SpannableStringBuilder(raw);
        style(s);
        String all = s.toString();
        // From the last line up, so earlier places do not move.
        for (int end = all.length(); end >= 0; ) {
            int from = all.lastIndexOf('\n', end - 1) + 1;
            if (end == 0) from = 0;
            int at = all.indexOf(Poem.BREAK, from);
            if (at > from && at + Poem.BREAK.length() < end) {
                int second = at + 1, stop = end - (Poem.BREAK.length() - 1);
                s.replace(at, at + Poem.BREAK.length(), "\n");
                span(s, new AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL), from, second);
                span(s, new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE), second, stop);
                if (stop < s.length()) { // a little air before the next verse
                    s.insert(stop, "\n");
                    span(s, new RelativeSizeSpan(0.5f), stop, stop + 1);
                }
            }
            end = from - 1;
        }
        return s;
    }

    private static void span(Spannable s, Object what, int from, int to) {
        if (to > from) s.setSpan(what, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static final int[] PAPER = {0xFFFFFFFF, 0xFFFAF1DC, 0xFF121722};
    private static final int[] INK = {0xFF1B2130, 0xFF3A2F1D, 0xFFEDE4CC};
    private static final int[] LINK = {0xFF8A6100, 0xFF8A6100, 0xFFFFD45C};

    /** The reading page: the whole article alone, with its contents, letter size and paper colour. */
    static Dialog read(Activity a, String head, String by, TextView words) {
        SharedPreferences kept = a.getSharedPreferences("reader", Activity.MODE_PRIVATE);
        int[] size = {kept.getInt("size", 20)}, paper = {kept.getInt("paper", 0)};
        Dialog d = new Dialog(a, android.R.style.Theme_Material_Light_NoActionBar);

        LinearLayout all = Ui.column(a);
        all.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout top = Ui.row(a);
        ProgressBar progress = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        ScrollView scroll = new ScrollView(a);
        LinearLayout page = Ui.column(a);
        page.setPadding(Ui.dp(a, 22), Ui.dp(a, 16), Ui.dp(a, 22), Ui.dp(a, 48));

        TextView title = Ui.text(a, head, 26, true);
        TextView sign = Ui.text(a, by + " · القراءة: " + minutes(words.getText().toString()) + " د", 13, false);
        if (!head.isEmpty()) page.addView(title);
        page.addView(sign);
        words.setTypeface(Typeface.createFromAsset(a.getAssets(), "fonts/amiri.ttf"));
        words.setLineSpacing(0, 1.3f);
        words.setPadding(0, Ui.dp(a, 16), 0, 0);
        // The index sits at the head of the article; a press goes to that part.
        LinearLayout index = Ui.column(a);
        List<Integer> parts = headings(words.getText());
        if (parts.size() > 1) {
            index.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 6));
            index.addView(Ui.text(a, "الفهرس", 17, true));
            for (int at : parts) {
                TextView line = Ui.text(a, "• " + title(words.getText(), at), 15, false);
                line.setMinHeight(Ui.dp(a, 40));
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setOnClickListener(v -> jump(words, scroll, at));
                index.addView(line);
            }
        }
        page.addView(index);
        page.addView(words);
        scroll.addView(page);

        Runnable dress = () -> {
            all.setBackgroundColor(PAPER[paper[0]]);
            title.setTextColor(INK[paper[0]]);
            sign.setTextColor(paper[0] == 2 ? 0xFFA59C88 : PostStyle.MUTED);
            words.setTextColor(INK[paper[0]]);
            words.setLinkTextColor(LINK[paper[0]]);
            words.setTextSize(size[0]);
            for (int i = 0; i < index.getChildCount(); i++) {
                ((TextView) index.getChildAt(i)).setTextColor(i == 0 ? INK[paper[0]] : LINK[paper[0]]);
            }
            for (LinearLayout row : new LinearLayout[]{top, (LinearLayout) all.getChildAt(all.getChildCount() - 1)}) {
                for (int i = 0; i < row.getChildCount(); i++) {
                    View child = row.getChildAt(i);
                    if (child instanceof TextView) ((TextView) child).setTextColor(LINK[paper[0]]);
                }
            }
            kept.edit().putInt("size", size[0]).putInt("paper", paper[0]).apply();
        };

        add(a, top, "✕ إغلاق", d::dismiss);
        add(a, top, "المحتويات", () -> contents(a, words, scroll));
        add(a, top, "أ−", () -> {
            size[0] = Math.max(15, size[0] - 2);
            dress.run();
        });
        add(a, top, "أ+", () -> {
            size[0] = Math.min(34, size[0] + 2);
            dress.run();
        });
        add(a, top, "الورق", () -> {
            paper[0] = (paper[0] + 1) % PAPER.length;
            dress.run();
        });
        if (headings(words.getText()).isEmpty()) top.getChildAt(1).setVisibility(View.GONE);

        all.addView(top);
        all.addView(progress, new LinearLayout.LayoutParams(-1, Ui.dp(a, 4)));
        all.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout tools = Ui.row(a);
        TextView listen = add(a, tools, "استمع", null);
        Speaker speaker = new Speaker(a, listen);
        String plain = words.getText().toString();
        listen.setOnClickListener(v -> speaker.toggle(head + "\n" + plain));
        add(a, tools, "مشاركة النص", () -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, (head.isEmpty() ? "" : head + "\n\n") + plain + "\n\n— " + by);
            a.startActivity(Intent.createChooser(send, "مشاركة"));
        });
        add(a, tools, "حفظ PDF", () -> PdfPages.save(a, head, by, words.getText()));
        all.addView(tools);
        // Opens where the reader left this text.
        SharedPreferences places = a.getSharedPreferences("reading_places", Activity.MODE_PRIVATE);
        String key = String.valueOf((head + plain).hashCode());
        scroll.post(() -> scroll.scrollTo(0, places.getInt(key, 0)));
        d.setOnDismissListener(x -> {
            speaker.stop();
            boolean finished = scroll.getScrollY() >= page.getHeight() - scroll.getHeight();
            places.edit().putInt(key, finished ? 0 : scroll.getScrollY()).apply();
        });
        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            int room = page.getHeight() - scroll.getHeight();
            progress.setProgress(room <= 0 ? 1000 : scroll.getScrollY() * 1000 / room);
        });
        dress.run();
        d.setContentView(all);
        d.show();
        return d;
    }

    private static TextView add(Activity a, LinearLayout row, String words, Runnable run) {
        TextView t = Ui.text(a, words, 15, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dp(a, 52));
        if (run != null) t.setOnClickListener(v -> run.run());
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return t;
    }

    private static void contents(Activity a, TextView words, ScrollView scroll) {
        List<Integer> at = headings(words.getText());
        String[] names = new String[at.size()];
        for (int i = 0; i < names.length; i++) names[i] = title(words.getText(), at.get(i));
        new AlertDialog.Builder(a).setTitle("المحتويات")
                .setItems(names, (dialog, i) -> jump(words, scroll, at.get(i))).show();
    }

    private static void jump(TextView words, ScrollView scroll, int at) {
        Layout layout = words.getLayout();
        if (layout != null) {
            scroll.smoothScrollTo(0, words.getTop() + words.getPaddingTop()
                    + layout.getLineTop(layout.getLineForOffset(at)));
        }
    }
}
