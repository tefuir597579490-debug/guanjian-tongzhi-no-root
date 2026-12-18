package com.dsh.wxantirevoke;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 关键词解析：支持中英文逗号、顿号、分号、换行等分隔符。
 */
public final class Keywords {

    private static final String SEPARATORS = "[,，、;；\\n\\r]+";

    private Keywords() {
    }

    public static List<String> parse(String text) {
        ArrayList<String> list = new ArrayList<String>();
        if (text != null && !text.trim().isEmpty()) {
            LinkedHashSet<String> set = new LinkedHashSet<String>();
            for (String part : text.split(SEPARATORS)) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    set.add(trimmed);
                }
            }
            list.addAll(set);
        }
        return list;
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
