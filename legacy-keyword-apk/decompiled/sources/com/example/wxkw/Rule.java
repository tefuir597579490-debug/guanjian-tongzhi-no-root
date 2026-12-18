package com.example.wxkw;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
/* loaded from: classes.dex */
public final class Rule {
    public final String body;
    public final String title;

    public Rule(String str, String str2) {
        this.title = str == null ? "" : str.trim();
        this.body = str2 != null ? str2.trim() : "";
    }

    public boolean isValid() {
        return !this.body.isEmpty();
    }

    public List<String> titleTerms() {
        return Keywords.parse(this.title);
    }

    public List<String> bodyTerms() {
        return Keywords.parse(this.body);
    }

    public boolean matches(String str, String str2, boolean z) {
        if (isValid()) {
            List<String> titleTerms = titleTerms();
            if (titleTerms.isEmpty() || containsAny(str, titleTerms, z)) {
                return containsAny(str2, bodyTerms(), z);
            }
            return false;
        }
        return false;
    }

    public boolean bodyMatchedButTitleNot(String str, String str2, boolean z) {
        if (isValid()) {
            List<String> titleTerms = titleTerms();
            return (titleTerms.isEmpty() || containsAny(str, titleTerms, z) || !containsAny(str2, bodyTerms(), z)) ? false : true;
        }
        return false;
    }

    private static boolean containsAny(String str, List<String> list, boolean z) {
        if (str != null && !str.isEmpty() && list != null && !list.isEmpty()) {
            if (z) {
                str = str.toLowerCase(Locale.ROOT);
            }
            Iterator<String> it = list.iterator();
            while (it.hasNext()) {
                String next = it.next();
                if (!next.isEmpty()) {
                    if (z) {
                        next = next.toLowerCase(Locale.ROOT);
                    }
                    if (str.contains(next)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static String toJson(List<Rule> list) {
        JSONArray jSONArray = new JSONArray();
        try {
            for (Rule rule : list) {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("t", rule.title);
                jSONObject.put("b", rule.body);
                jSONArray.put(jSONObject);
            }
        } catch (Throwable unused) {
        }
        return jSONArray.toString();
    }

    public static List<Rule> fromJson(String str) {
        ArrayList arrayList = new ArrayList();
        if (str != null && !str.trim().isEmpty()) {
            try {
                JSONArray jSONArray = new JSONArray(str);
                for (int i = 0; i < jSONArray.length(); i++) {
                    JSONObject optJSONObject = jSONArray.optJSONObject(i);
                    if (optJSONObject != null) {
                        Rule rule = new Rule(optJSONObject.optString("t", ""), optJSONObject.optString("b", ""));
                        if (rule.isValid()) {
                            arrayList.add(rule);
                        }
                    }
                }
            } catch (Throwable unused) {
            }
        }
        return arrayList;
    }
}
