package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;

/**
 * A short question over a screen (24 Dec 2026, the approved picture 485): a low, wide box with an icon, the question and its answers beside it, instead of the
 * TV's own narrow one. The first answer is the main one and has the focus, unless {@link #safe} names another; words longer than the box are read first (Box). Back closes it.
 */
public final class Ask {
    /** what an answer does; false keeps the question open (a name that cannot be kept) */
    public interface Answer { boolean run(); }

    public final Dialog dialog;
    private final Activity a;
    private final GlassStyle.Look look;
    private final Box box;
    private EditText field;
    private TextView first, focus;
    private boolean alone;
    private long drawnAt;   // uptimeMillis; 0: not on the screen yet

    public Ask(Activity a, int icon, String title, String line) {
        this.a = a;
        look = GlassSource.look(a);
        dialog = FocusGuard.dialog(new Dialog(a, android.R.style.Theme_Material_NoActionBar));
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOwnerActivity(a);
        box = Box.make(a, Wide.face(a, look), look.text, look.sub, null, Dir.layout());
        Wide.big(box);
        box.title.setText(title);
        box.lead(Wide.icon(a, look, icon, 64));
        if (line != null && !line.isEmpty()) box.content.addView(Wide.text(a, line, Compact.BODY_SP, "Regular", look.sub));
    }

    /** a line to type in, under the words; its keyboard opens with the question */
    public EditText field(String text, String hint) {
        field = new EditText(a);
        field.setId(View.generateViewId());
        field.setTypeface(OurFace.of(a, OurFace.REGULAR));   // R-1368
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);   // the person's own words are not for the keyboard's dictionary
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, Compact.BODY_SP);
        field.setTextColor(look.text);
        field.setHintTextColor(look.sub);
        field.setHint(hint);
        field.setText(text);
        field.setSelection(field.getText().length());
        field.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        field.setPadding(GlassPaint.dp(a, 16), GlassPaint.dp(a, 10), GlassPaint.dp(a, 16), GlassPaint.dp(a, 10));
        field.setOnFocusChangeListener((v, has) -> field.setHintTextColor(has ? look.onFocusSub : look.sub));   // before card(): it keeps this one
        GlassPaint.card(field, look, Theme.RADIUS_BUTTON_DP);
        box.content.addView(field, Wide.under(a, 12));
        return field;
    }

    public Ask answer(String label, Answer act) {
        TextView t = Wide.button(a, look, label, v -> { if (act == null || act.run()) dialog.dismiss(); });
        box.side().addView(t, Wide.under(a, first == null ? 0 : 10));
        if (first == null) first = t;
        return this;
    }

    /** the last answer added takes something away: its word in the warning colour */
    public Ask warn() {
        TextView t = (TextView) box.side().getChildAt(box.side().getChildCount() - 1);
        t.setTextColor(look.warn);
        GlassPaint.follow(t, look);
        return this;
    }

    /** the last answer added is the safe one: the focus starts on it (a stray OK changes nothing) */
    public Ask safe() {
        focus = (TextView) box.side().getChildAt(box.side().getChildCount() - 1);
        return this;
    }

    /** R-1827: nobody opened this question, it comes over the home by itself: a key pressed before it was there for half a second is not an answer */
    public Ask byItself() {
        alone = true;
        return this;
    }

    public Dialog show() {
        dialog.setContentView(box.page);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.62f);
        if (field != null) {
            field.setNextFocusDownId(first.getId());   // ▼ from the line goes to the main answer beside it
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        }
        if (alone) dialog.setOnKeyListener((d, code, e) -> !AdhanKeys.reserved(code) && FreshAsk.early(e.getDownTime(), SystemClock.uptimeMillis(), drawnAt));
        dialog.show();
        if (alone) AfterFrame.run(box.page, () -> drawnAt = SystemClock.uptimeMillis());   // no frame: a second later, so the keys always come back
        if (field != null) field.requestFocus(); else box.focusFirst(focus != null ? focus : first);
        return dialog;
    }
}
