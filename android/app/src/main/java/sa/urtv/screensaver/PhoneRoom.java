package sa.urtv.screensaver;

/**
 * What the game-only phone server (QuizServer) needs from a room: «الأسرع» is one (QuizRoom), the party games' «اللعب بالجوالات» is the other (GamePhoneRoom).
 * Both are held in memory only; the server routes nothing else (docs/QUIZ.md, docs/GAMES-PHONES.md).
 */
interface PhoneRoom {
    /** the four-digit room code the phone's address carries */
    String code();
    QuizRoom.Result join(String code, String name, int color, String token);
    /** the same with the character the person chose (GamePeople.IDS, null when the page has none); a room with no characters takes the join as it always did */
    default QuizRoom.Result join(String code, String name, int color, String token, String person) { return join(code, name, color, token); }
    /** the people of this home, while their numbers are on (HomeStore): {name, character} of an id, null for none; `add` makes a new person and gives the id, "" when it cannot */
    interface Homes { String[] of(String id); String add(String name, String look); }
    /** the same with who of the home it is: an id, «new» for a new person, null or anything else a guest */
    default QuizRoom.Result join(String code, String name, int color, String token, String person, String home) { return join(code, name, color, token, person); }
    /** the characters that are taken, as a JSON list, for a phone that has just been refused one («[]» in a room without them) */
    default String takenPeople() { return "[]"; }
    /** the phone's own state as JSON, in the phone's language */
    String stateFor(String token, boolean en);
    /** `q` is the card or question the phone answers, `a` its choice, `x` free text (unused by most); null = taken, else the short error */
    String answer(String token, int q, int a, String x);
    /** the most a phone's own word about its way counts for: a press is never moved further back than this */
    int AGO_MAX = 600;
    /** the same, pressed `ago` ms before it reached us (the phone's own half round trip and what it waited to be sent): a far phone is not later than a near one. Kept by the rooms that ask who was first. */
    default String answer(String token, int q, int a, String x, long ago) { return answer(token, q, a, x); }
    void leave(String token);
    /** a drawing card's strokes (only the drawing game's room takes them, at /api/draw): null = taken, else the short error */
    default String draw(String token, int q, String x) { return "route"; }
}
