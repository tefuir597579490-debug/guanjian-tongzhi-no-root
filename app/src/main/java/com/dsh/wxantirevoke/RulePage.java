package com.dsh.wxantirevoke;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 「规则」页（浅色极简）：白卡规则列表 + 每条「仅标题命中」开关 + 顶部保存。
 */
public final class RulePage {

    private final Activity activity;
    private final SharedPreferences prefs;
    private final LinearLayout rulesContainer;
    private final View root;

    public RulePage(Activity activity) {
        this.activity = activity;
        this.prefs = activity.getSharedPreferences(KwConfig.PREFS, 0);

        int pad = Ui.dp(activity, 18);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(activity, 12), pad, pad);
        root.setBackgroundColor(0x00000000);

        // 标题 + 保存
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(activity, "规则", 26f, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(Ui.iconButton(activity, R.drawable.ic_save, Ui.ACCENT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { save(); }
                }), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(header, Ui.lp(0, 0));

        // 规则白卡
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.cardBg(activity));
        card.setPadding(Ui.dp(activity, 6), Ui.dp(activity, 6),
                Ui.dp(activity, 6), Ui.dp(activity, 6));
        Ui.shadow(card);
        root.addView(card, Ui.lp(0, Ui.dp(activity, 12)));

        rulesContainer = new LinearLayout(activity);
        rulesContainer.setOrientation(LinearLayout.VERTICAL);
        card.addView(rulesContainer, Ui.lp(0, 0));

        TextView addRule = Ui.button(activity, "＋ 添加规则");
        addRule.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addRuleRow("", "", false);
            }
        });
        card.addView(addRule, Ui.lp(0, Ui.dp(activity, 12)));

        TextView hint = Ui.text(activity,
                "标题填发送者/群名（留空=任意）；正文多个关键词用逗号分隔，命中任一即可。"
                        + "打开「仅标题命中」后标题匹配即提醒。",
                12f, Ui.SUB);
        card.addView(hint, Ui.lp(0, Ui.dp(activity, 10)));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(0x00000000);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, Ui.navigationBarHeight(activity));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        this.root = scroll;
        load();
    }

    public View getView() {
        return root;
    }

    // ---------------- 规则行 ----------------

    private void addRuleRow(String title, String body, boolean titleOnly) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 14);
        row.setPadding(pad, pad, pad, pad);

        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView index = Ui.text(activity, "", 13f, Ui.SUB);
        index.setGravity(Gravity.CENTER);
        index.setId(R.id.tv_rule_index);
        int is = Ui.dp(activity, 26);
        LinearLayout.LayoutParams indexLp = new LinearLayout.LayoutParams(is, is);
        indexLp.rightMargin = Ui.dp(activity, 12);
        index.setBackground(Ui.softBg(activity, 13));
        top.addView(index, indexLp);

        EditText etTitle = Ui.edit(activity, "标题：发送者/群名（留空=任意）");
        etTitle.setText(title == null ? "" : title);
        etTitle.setId(R.id.et_rule_title);
        top.addView(etTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View delete = Ui.iconButton(activity, R.drawable.ic_trash, Ui.DANGER,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        rulesContainer.removeView(row);
                        renumberRules();
                    }
                });
        delete.setId(R.id.btn_rule_delete);
        delete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rulesContainer.removeView(row);
                renumberRules();
            }
        });
        top.addView(delete, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(top, Ui.lp(0, 0));

        row.addView(Ui.line(activity), Ui.lp(0, Ui.dp(activity, 4)));

        EditText etBody = Ui.edit(activity, "正文关键词（逗号分隔，命中任一即可）");
        etBody.setText(body == null ? "" : body);
        etBody.setId(R.id.et_rule_body);
        row.addView(etBody, Ui.lp(0, 0));

        LinearLayout titleOnlyRow = new LinearLayout(activity);
        titleOnlyRow.setOrientation(LinearLayout.HORIZONTAL);
        titleOnlyRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(activity, "仅标题命中", 13f, Ui.TEXT);
        titleOnlyRow.addView(t, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        GlassSwitch sw = Ui.toggle(activity);
        sw.setTag("rule_title_only");
        sw.setChecked(titleOnly, false);
        titleOnlyRow.addView(sw, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(titleOnlyRow, Ui.lp(0, Ui.dp(activity, 4)));

        rulesContainer.addView(row, Ui.lp(0, Ui.dp(activity, 14)));
        renumberRules();
    }

    private void renumberRules() {
        for (int i = 0; i < rulesContainer.getChildCount(); i++) {
            View child = rulesContainer.getChildAt(i);
            TextView index = child.findViewById(R.id.tv_rule_index);
            if (index != null) {
                index.setText(String.valueOf(i + 1));
            }
        }
    }

    private List<Rule> collectRules() {
        ArrayList<Rule> list = new ArrayList<Rule>();
        for (int i = 0; i < rulesContainer.getChildCount(); i++) {
            View child = rulesContainer.getChildAt(i);
            EditText etTitle = child.findViewById(R.id.et_rule_title);
            EditText etBody = child.findViewById(R.id.et_rule_body);
            if (etBody != null) {
                View sw = child.findViewWithTag("rule_title_only");
                boolean titleOnly = sw instanceof GlassSwitch && ((GlassSwitch) sw).isChecked();
                Rule rule = new Rule(etTitle == null ? "" : etTitle.getText().toString(),
                        etBody.getText().toString(), titleOnly);
                if (rule.isValid()) {
                    list.add(rule);
                }
            }
        }
        return list;
    }

    // ---------------- 载入 / 保存 ----------------

    private void load() {
        rulesContainer.removeAllViews();
        List<Rule> rules = Rule.fromJson(prefs.getString(KwConfig.KEY_RULES, ""));
        if (rules.isEmpty()) {
            String legacy = prefs.getString(KwConfig.KEY_KEYWORDS, "");
            if (!Keywords.parse(legacy).isEmpty()) {
                addRuleRow("", legacy, false);
            }
        } else {
            for (Rule rule : rules) {
                addRuleRow(rule.title, rule.body, rule.titleOnly);
            }
        }
        if (rulesContainer.getChildCount() == 0) {
            addRuleRow("", "", false);
        }
    }

    private void save() {
        List<Rule> rules = collectRules();
        if (rules.isEmpty()) {
            Toast.makeText(activity, "没有有效规则：正文不能为空", Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.edit()
                .putString(KwConfig.KEY_RULES, Rule.toJson(rules))
                .putString(KwConfig.KEY_KEYWORDS, "")
                .apply();
        KwPrefs.invalidate();
        ConfigPublisher.publish(activity);
        Toast.makeText(activity, "已保存 " + rules.size() + " 条规则，立即生效",
                Toast.LENGTH_SHORT).show();
    }
}
