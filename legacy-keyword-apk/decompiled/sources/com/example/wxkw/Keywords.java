package com.example.wxkw;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
/* loaded from: classes.dex */
public final class Keywords {
    private static final String SEPARATORS = "[,，、;；\\n\\r]+";

    private Keywords() {
    }

    public static List<String> parse(String str) {
        ArrayList arrayList = new ArrayList();
        if (str != null && !str.trim().isEmpty()) {
            String[] split = str.split(SEPARATORS);
            LinkedHashSet linkedHashSet = new LinkedHashSet();
            for (String str2 : split) {
                String trim = str2.trim();
                if (!trim.isEmpty()) {
                    linkedHashSet.add(trim);
                }
            }
            arrayList.addAll(linkedHashSet);
        }
        return arrayList;
    }

    public static String joinForDisplay(List<String> list) {
        if (list.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(" / ");
            }
            sb.append(list.get(i));
        }
        return sb.toString();
    }
}
