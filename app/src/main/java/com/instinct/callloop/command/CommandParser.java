package com.instinct.callloop.command;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline Hinglish command parser.
 *
 * Everything here runs on the phone: plain text pattern matching, no network,
 * no API key, no speech recognition. It understands exactly the settings this
 * app can change and nothing else.
 */
public final class CommandParser {

    /** What the parser understood. Unset fields stay null. */
    public static final class Result {
        public String phone;
        public Double gapValue;
        public Boolean gapIsMinutes;
        public Integer maxCalls;
        public Integer timerMode; // 1 = call ke baad, 2 = call ke saath
        public final Map<String, Boolean> switches = new LinkedHashMap<String, Boolean>();

        public boolean isEmpty() {
            return phone == null && gapValue == null && maxCalls == null
                    && timerMode == null && switches.isEmpty();
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            if (phone != null) {
                sb.append(phone);
            }
            if (gapValue != null) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                if (gapIsMinutes && gapValue.doubleValue() >= 60 && gapValue.doubleValue() % 60 == 0) {
                    sb.append("har ").append(num(gapValue.doubleValue() / 60)).append(" ghante");
                } else {
                    sb.append("har ").append(num(gapValue)).append(gapIsMinutes ? " minute" : " second");
                }
            }
            if (maxCalls != null) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(maxCalls == 0 ? "max calls: kabhi band nahi" : "max " + maxCalls + " call");
            }
            if (timerMode != null) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(timerMode == 1 ? "timer: call ke baad" : "timer: call ke saath");
            }
            for (Map.Entry<String, Boolean> e : switches.entrySet()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(label(e.getKey())).append(e.getValue() ? " ON" : " OFF");
            }
            return sb.toString();
        }
    }

    private static final Pattern P_NUM_PAR = Pattern.compile(
            "(\\+?\\d[\\d\\s\\-]{2,16}\\d)\\s*(?:par|pe|ko|number|numbar)\\b");
    private static final Pattern P_NUM_WORD = Pattern.compile(
            "(?:number|numbar|no)\\s*[:\\-]?\\s*(\\+?\\d[\\d\\s\\-]{2,16}\\d)");
    private static final Pattern P_NUM_PLAIN = Pattern.compile("(\\+?\\d{10,13})");
    private static final Pattern P_NUM_CALL = Pattern.compile(
            "(?:call|dial|lagao|mila)\\s*(?:to\\s*|par\\s*)?(\\+?\\d{4,13})\\b");
    private static final Pattern P_NUM_BARE = Pattern.compile("[+\\d\\s\\-]{4,20}");

    private static final Pattern P_INTERVAL = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(seconds?|secs?|sec|minutes?|mins?|min|ghante|ghanta|hours?|hrs?|hr)\\b");

    private static final Pattern P_MAX = Pattern.compile(
            "(?:max|maxcalls|maximum|adhiktam)\\s*[:\\-]?\\s*(\\d{1,3})");
    private static final Pattern P_CALLS = Pattern.compile(
            "(\\d{1,3})\\s*(?:calls?|baar|bar|dafa|baari)\\b");

    private static final Pattern P_TIMER = Pattern.compile(
            "(?:timer|mode)\\s*[:\\-]?\\s*([12])\\b");

    private static final String ON_WORDS = "on|chalu|chaloo|start|enable|haan|ha|yes";
    private static final String OFF_WORDS = "off|band|bandh|bnd|stop|disable|nahi|no";

    /** keyword pattern, setting key, label */
    private static final String[][] SWITCHES = {
            {"auto[\\s\\-]?cut", "autoCut", "Auto-cut"},
            {"speaker|spk", "speaker", "Speaker"},
            {"mute", "mute", "Mute"},
            {"hold", "hold", "Hold"},
            {"vibrate|vibration", "vibrate", "Vibrate"},
            {"data[\\s\\-]?check|data", "dataCheck", "Data check"},
            {"boot|restart", "boot", "Boot restart"},
            {"summary|summery", "summary", "Loop summary"},
    };

    private CommandParser() {
    }

    public static Result parse(String raw) {
        Result r = new Result();
        if (raw == null) {
            return r;
        }
        String s = normalize(raw);
        if (s.length() == 0) {
            return r;
        }

        // 1. interval first, so its digits are never read as a phone number
        Matcher m = P_INTERVAL.matcher(s);
        if (m.find()) {
            try {
                double v = Double.parseDouble(m.group(1));
                String unit = m.group(2);
                boolean minutes = !(unit.startsWith("sec") || unit.equals("s"));
                if (unit.startsWith("ghant") || unit.startsWith("hour") || unit.startsWith("hr")) {
                    v = v * 60.0;
                    minutes = true;
                }
                if (v > 0 && v <= 100000) {
                    r.gapValue = v;
                    r.gapIsMinutes = minutes;
                }
            } catch (NumberFormatException ignored) {
            }
        }

        // 2. max calls
        m = P_MAX.matcher(s);
        if (m.find()) {
            r.maxCalls = clampInt(m.group(1));
        } else {
            m = P_CALLS.matcher(s);
            if (m.find()) {
                r.maxCalls = clampInt(m.group(1));
            }
        }

        // 3. timer mode
        boolean afterCall = s.contains("call ke baad") || s.contains("call ke bad");
        boolean stopAfter = s.matches(".*call ke ba+d\\s*(?:band|bandh|stop|bnd).*");
        if (s.contains("call ke saath") || s.contains("call ke sath")) {
            r.timerMode = 2;
        } else if (afterCall && !stopAfter) {
            r.timerMode = 1;
        } else {
            m = P_TIMER.matcher(s);
            if (m.find()) {
                r.timerMode = Integer.valueOf(m.group(1));
            }
        }

        // 4. phone number
        String digits = null;
        m = P_NUM_PAR.matcher(s);
        if (m.find()) {
            digits = onlyDigits(m.group(1));
        }
        if (digits == null) {
            m = P_NUM_WORD.matcher(s);
            if (m.find()) {
                digits = onlyDigits(m.group(1));
            }
        }
        if (digits == null) {
            m = P_NUM_CALL.matcher(s);
            if (m.find()) {
                digits = onlyDigits(m.group(1));
            }
        }
        if (digits == null) {
            m = P_NUM_PLAIN.matcher(s);
            if (m.find()) {
                digits = onlyDigits(m.group(1));
            }
        }
        if (digits == null && P_NUM_BARE.matcher(s).matches()) {
            // the whole line is just a number, e.g. "1991"
            digits = onlyDigits(s);
        }
        if (digits != null && digits.length() >= 4 && digits.length() <= 13) {
            r.phone = digits;
        }

        // 5. existing switches
        for (String[] sw : SWITCHES) {
            Boolean state = switchState(s, sw[0]);
            if (state != null) {
                r.switches.put(sw[1], state);
            }
        }

        return r;
    }

    private static Boolean switchState(String s, String keyword) {
        String kw = "(?:" + keyword + ")";
        Pattern after = Pattern.compile(kw + "\\s*(?:ko\\s*)?(?:the\\s*)?(" + ON_WORDS + "|" + OFF_WORDS + ")\\b");
        Matcher m = after.matcher(s);
        if (m.find()) {
            return isOn(m.group(1));
        }
        Pattern before = Pattern.compile("\\b(" + ON_WORDS + "|" + OFF_WORDS + ")\\s*(?:karo\\s*|kar\\s*)?" + kw + "\\b");
        m = before.matcher(s);
        if (m.find()) {
            return isOn(m.group(1));
        }
        return null;
    }

    private static boolean isOn(String word) {
        return Pattern.matches(ON_WORDS, word);
    }

    private static String normalize(String in) {
        StringBuilder sb = new StringBuilder(in.length());
        for (int i = 0; i < in.length(); i++) {
            char c = Character.toLowerCase(in.charAt(i));
            if (c >= '\u0966' && c <= '\u096F') { // Devanagari digits
                sb.append((char) ('0' + (c - '\u0966')));
            } else if (c >= '\u0660' && c <= '\u0669') { // Arabic-Indic digits
                sb.append((char) ('0' + (c - '\u0660')));
            } else {
                sb.append(c);
            }
        }
        String s = sb.toString().toLowerCase(Locale.ROOT);
        s = s.replace('\u2018', '\'').replace('\u2019', '\'');
        s = s.replaceAll("[\\r\\n\\t]+", " ");
        s = s.replaceAll("\\s+", " ");
        return s.trim();
    }

    private static String onlyDigits(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static Integer clampInt(String s) {
        try {
            int v = Integer.parseInt(s);
            if (v < 0) {
                return null;
            }
            return Integer.valueOf(Math.min(v, 999));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String num(double d) {
        if (d == Math.rint(d)) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    private static String label(String key) {
        if ("autoCut".equals(key)) {
            return "Auto-cut";
        }
        if ("speaker".equals(key)) {
            return "Speaker";
        }
        if ("mute".equals(key)) {
            return "Mute";
        }
        if ("hold".equals(key)) {
            return "Hold";
        }
        if ("vibrate".equals(key)) {
            return "Vibrate";
        }
        if ("dataCheck".equals(key)) {
            return "Data check";
        }
        if ("boot".equals(key)) {
            return "Boot restart";
        }
        if ("summary".equals(key)) {
            return "Loop summary";
        }
        return key;
    }
}
