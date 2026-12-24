package sa.urtv.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 4.5 «ختمة البيت» as the phone's page gets it and asks for it. No Android in here: tests/phone_test.py runs it behind the real server, with two phones on one part. */
public final class KhatmaJson {
    private KhatmaJson() { }

    /** everything the page draws: the parts as KhatmaRule says one («f», «t3», «d3», «d0»), the names with their numbers, a goal only while it lies ahead */
    static Map<String, Object> state(KhatmaRule.State s, String past, String today) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id);
        m.put("active", s.active());
        m.put("whole", s.whole());
        m.put("on", s.on);
        m.put("done", s.done());
        m.put("goal", KhatmaRule.ahead(s, today) == 0 ? "" : s.goal);
        m.put("share", s.share);
        List<Object> people = new ArrayList<>(), parts = new ArrayList<>(), days = new ArrayList<>();
        for (KhatmaRule.Person p : s.people) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("id", p.id);
            one.put("name", p.name);
            one.put("twin", s.twin(p.id));
            people.add(one);
        }
        for (int i = 1; i <= KhatmaRule.PARTS; i++) parts.add(s.part(i));
        for (String d : KhatmaRule.days(past)) days.add(d);
        m.put("people", people);
        m.put("parts", parts);
        m.put("past", days);
        return m;
    }

    /** what one press still brings back, until a new khatma starts: {@code ended} its number, {@code out} the name taken out */
    static Map<String, Object> back(Map<String, Object> m, KhatmaRule.State s, KhatmaRule.Gone gone) {
        if (!gone.khatma(s).isEmpty()) m.put("ended", gone.khatma(s));
        KhatmaRule.Person p = gone.name(s);
        if (p == null) return m;
        Map<String, Object> one = new LinkedHashMap<>();
        one.put("id", p.id);
        one.put("name", p.name);
        m.put("out", one);
        return m;
    }

    /** a request that Schema let through, as the words KhatmaRule.change reads */
    static Map<String, String> words(Map<String, Object> v) {
        Map<String, String> q = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : v.entrySet()) if (!e.getKey().equals("op")) q.put(e.getKey(), String.valueOf(e.getValue()));
        return q;
    }

    /** the answer to a press: the word («ok», «same», «late»…) and what is there now, whoever was first */
    static Map<String, Object> answer(String word, int who, Map<String, Object> now) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("word", word);
        m.put("who", who);
        m.putAll(now);
        return m;
    }
}
