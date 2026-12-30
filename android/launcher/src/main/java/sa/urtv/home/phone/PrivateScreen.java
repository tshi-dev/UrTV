package sa.urtv.home.phone;

/**
 * Marks a screen the phone's remote keys never reach: the one where the owner decides about a phone (PhoneActivity). A phone that is already
 * allowed must not be able to press «سماح» for another.
 */
public interface PrivateScreen {
    /** ...and a linked phone that waits for the answer given here may go on asking (it is not told «busy»): only its keys and its text are refused */
    interface Asks extends PrivateScreen { }
}
