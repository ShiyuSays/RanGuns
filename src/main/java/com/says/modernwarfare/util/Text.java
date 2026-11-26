package com.says.modernwarfare.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Adventure 组件小工具。物品名与 lore 一律关闭默认斜体。
 */
public final class Text {

    private Text() {
    }

    public static Component plain(String text) {
        return Component.text(text).decoration(TextDecoration.ITALIC, false);
    }

    public static Component color(String text, NamedTextColor color) {
        return plain(text).color(color);
    }

    public static Component colored(String text, NamedTextColor color, boolean bold) {
        Component component = color(text, color);
        return bold ? component.decorate(TextDecoration.BOLD) : component;
    }

    public static Component greenYellow(String text) {
        return plain(text).color(TextColor.color(0xADFF2F));
    }

    public static List<Component> lore(Component... lines) {
        List<Component> result = new ArrayList<>(lines.length);
        for (Component line : lines) {
            result.add(line.decoration(TextDecoration.ITALIC, false));
        }
        return result;
    }

    public static Component countLine(String label, int current, int required, NamedTextColor labelColor) {
        return Component.text(label + " ", labelColor)
                .append(Component.text(current, current >= required ? NamedTextColor.GREEN : NamedTextColor.YELLOW))
                .append(Component.text(" / " + required, NamedTextColor.GRAY))
                .decoration(TextDecoration.ITALIC, false);
    }
}
