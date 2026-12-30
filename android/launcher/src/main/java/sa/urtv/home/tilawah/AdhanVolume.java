package sa.urtv.home.tilawah;

/** What to do with the TV's volume when an adhan ends, with no Android in it (tests/AdhanVoicesRun.java runs it). */
final class AdhanVolume {
    private AdhanVolume() { }

    /**
     * The level to put the TV's volume back to, or -1 to leave it alone. The volume is put back to what it was (saved) unless the person
     * changed it during the adhan (current is not the level the adhan set): then it stays where they put it.
     * saved -1: nothing was saved. level -1: the level the adhan set is not known (a restart of the player): put it back.
     * mutedNow: the TV was muted while the adhan played (#80). Android says 0 for a muted stream, which is no level the person chose: the old one
     * goes back under the mute ({@link #muteAgain}); before, an unmute after the adhan was as loud as the adhan.
     */
    static int restore(int saved, int level, int current, boolean mutedNow) {
        if (saved < 0) return -1;
        if (mutedNow) return saved;
        if (level >= 0 && current != level) return -1;
        return saved;
    }

    /**
     * R-1776: the level the person gave this adhan with the remote ({@code current} is not {@code level}, the one it was set to), or -1: they left it alone. Kept while the adhan
     * is paused or cut for a moment: it goes on as loud as they left it, not at its own level again. A muted stream says 0, which is no level.
     */
    static int hand(int level, int current, boolean mutedNow) { return mutedNow || level < 0 || current == level ? -1 : current; }

    /**
     * R-1776: how loud the adhan goes on: the person's {@code hand}, else its {@code own} level (-1: as the TV is). Not the hand when the TV's volume is by now again what the adhan had set
     * ({@code from}): then the change was a passing one (a voice search turns the sound down and up again), and the adhan is not left quiet.
     */
    static int goesOnAt(int hand, int from, int now, int own) { return hand < 0 || now == from ? own : hand; }

    /** R-1784: that change was a passing one: it is over for good, not only for this going on */
    static boolean passing(int hand, int from, int now) { return hand >= 0 && now == from; }

    /**
     * R-1785: is the TV muted because somebody muted it? Android mutes a stream that is set to 0, so an adhan or a preview at 0% finds a mute that is its own. {@code open}: it was not muted
     * after its level was set (so what mutes it later is somebody's); not known after a restart of the player, and then a level of 0 speaks for itself.
     */
    static boolean theirMute(boolean mutedNow, int level, boolean open) { return mutedNow && (level != 0 || open); }

    /**
     * The TV was muted when the adhan came (the owner's TCL test: muted before, unmuted after): the adhan is heard, and the TV is muted again
     * when its volume goes back. Not when the person changed the volume during the adhan (restoreTo -1): then they chose to hear it.
     * The same for a mute of the person's during the adhan (#80): a level set can end a mute by itself, so it is muted again after it.
     */
    static boolean muteAgain(boolean muted, int restoreTo) {
        return muted && restoreTo >= 0;
    }
}
