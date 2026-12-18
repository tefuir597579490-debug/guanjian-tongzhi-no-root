package com.dsh.wxantirevoke;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 一条匹配规则：标题（发送者/群名，留空 = 任意发送者）+ 正文关键词。
 *
 * - 默认：标题与正文都要满足，多条规则任一成立即提醒；
 * - titleOnly：仅标题命中即提醒（正文可留空）。
 */
public final class Rule {

    public final String title;
    public final String body;
    public final boolean titleOnly;

    public Rule(String title, String body) {
        this(title, body, false);
    }

    public Rule(String title, String body, boolean titleOnly) {
        this.title = title == null ? "" : title.trim();
        this.body = body != null ? body.trim() : "";
        this.titleOnly = titleOnly;
    }

    public boolean isValid() {
        return !this.body.isEmpty() || this.titleOnly;
    }

    public List<String> titleTerms() {
        return Keywords.parse(this.title);
    }

    public List<String> bodyTerms() {
        return Keywords.parse(this.body);
    }

    public boolean matches(String title, String body, boolean ignoreCase) {
        if (!isValid()) {
            return false;
        }
        List<String> titleTerms = titleTerms();
        if (titleOnly) {
            return titleTerms.isEmpty() || containsAny(title, titleTerms, ignoreCase);
        }
        if (titleTerms.isEmpty() || containsAny(title, titleTerms, ignoreCase)) {
            return containsAny(body, bodyTerms(), ignoreCase);
        }
        return false;
    }

    public boolean bodyMatchedButTitleNot(String title, String body, boolean ignoreCase) {
        if (isValid() && !titleOnly) {
            List<String> titleTerms = titleTerms();
            return !(titleTerms.isEmpty() || containsAny(title, titleTerms, ignoreCase)
                    || !containsAny(body, bodyTerms(), ignoreCase));
        }
        return false;
    }

    private static boolean containsAny(String text, List<String> terms, boolean ignoreCase) {
        if (text != null && !text.isEmpty() && terms != null && !terms.isEmpty()) {
            if (ignoreCase) {
                text = text.toLowerCase(Locale.ROOT);
            }
            for (String term : terms) {
                if (!term.isEmpty()) {
                    String t = ignoreCase ? term.toLowerCase(Locale.ROOT) : term;
                    if (text.contains(t)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static String toJson(List<Rule> rules) {
        JSONArray array = new JSONArray();
        try {
            for (Rule rule : rules) {
                JSONObject obj = new JSONObject();
                obj.put("t", rule.title);
                obj.put("b", rule.body);
                obj.put("o", rule.titleOnly);
                array.put(obj);
            }
        } catch (Throwable ignored) {
            // 忽略
        }
        return array.toString();
    }

    public static List<Rule> fromJson(String json) {
        ArrayList<Rule> list = new ArrayList<Rule>();
        if (json != null && !json.trim().isEmpty()) {
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.optJSONObject(i);
                    if (obj != null) {
                        Rule rule = new Rule(obj.optString("t", ""), obj.optString("b", ""),
                                obj.optBoolean("o", false));
                        if (rule.isValid()) {
                            list.add(rule);
                        }
                    }
                }
            } catch (Throwable ignored) {
                // 忽略
            }
        }
        return list;
    }
}
