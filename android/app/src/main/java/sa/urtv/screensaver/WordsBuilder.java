package sa.urtv.screensaver;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;

/**
 * The settings' dialogs in «اللغة» (Words.of): every title, message, list and button the code gives in Arabic is shown in English when the
 * setting is English, and as it is with Arabic, the default (Words.of gives the text itself). own(): a list whose choices are each in their
 * own language («اللغة»: العربية, English), never translated. SettingsActivity.Dlg is one of these. Every dialog is the wide box (WideBox); whole(): one
 * that has a wide page of its own (a list beside its picture) keeps the title above it.
 */
class WordsBuilder extends AlertDialog.Builder {
    private boolean own, whole, panel, list;
    private CharSequence title, message;
    private int icon;
    private final GlassStyle.Look look;

    WordsBuilder(Context c, GlassStyle.Look look) { super(c, look.light ? R.style.UrDialogLight : R.style.UrDialog); this.look = look; }   // the glass of now

    WordsBuilder own() { own = true; return this; }
    WordsBuilder whole() { whole = true; return this; }

    /** the words as the dialog shows them (Words, unless own()): a page in place of the dialog shows the same (SettingsActivity.Page) */
    CharSequence[] shown(CharSequence[] t) { return w(t); }
    CharSequence shown(CharSequence t) { return w(t); }

    private CharSequence w(CharSequence t) { return own || t == null ? t : Words.of(t.toString()); }
    private CharSequence[] w(CharSequence[] t) { return own ? t : Words.of(t); }

    /** every dialog of this app is made here (Builder.show() too): Android 8.0's guard */
    @Override public AlertDialog create() {
        if (whole) super.setTitle(title);
        AlertDialog d = FocusGuard.dialog(super.create());
        if (!whole) WideBox.lay(d, look, title, message, icon, panel, list);
        return d;
    }

    // the title, the message and the icon are the box's own views, not the dialog's
    @Override public AlertDialog.Builder setTitle(CharSequence t) { title = w(t); return this; }
    @Override public AlertDialog.Builder setMessage(CharSequence t) { message = w(t); return this; }
    @Override public AlertDialog.Builder setIcon(int drawable) { icon = drawable; return this; }
    @Override public AlertDialog.Builder setView(android.view.View v) { panel = true; return super.setView(v); }
    @Override public AlertDialog.Builder setPositiveButton(CharSequence t, DialogInterface.OnClickListener l) { return super.setPositiveButton(w(t), l); }
    @Override public AlertDialog.Builder setNegativeButton(CharSequence t, DialogInterface.OnClickListener l) { return super.setNegativeButton(w(t), l); }
    @Override public AlertDialog.Builder setNeutralButton(CharSequence t, DialogInterface.OnClickListener l) { return super.setNeutralButton(w(t), l); }
    @Override public AlertDialog.Builder setItems(CharSequence[] t, DialogInterface.OnClickListener l) { panel = list = true; return super.setItems(w(t), l); }
    @Override public AlertDialog.Builder setSingleChoiceItems(CharSequence[] t, int checked, DialogInterface.OnClickListener l) {
        panel = list = true;
        return super.setSingleChoiceItems(w(t), checked, l);
    }
    @Override public AlertDialog.Builder setMultiChoiceItems(CharSequence[] t, boolean[] checked, DialogInterface.OnMultiChoiceClickListener l) {
        panel = list = true;
        return super.setMultiChoiceItems(w(t), checked, l);
    }
}
