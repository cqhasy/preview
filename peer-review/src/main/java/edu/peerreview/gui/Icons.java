package edu.peerreview.gui;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import java.awt.Color;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** SVG 线性图标（resources/icons），按颜色缓存。图标风格参考 Vercel Geist / Adobe Spectrum 的 1.8px 线宽。 */
final class Icons {

    private static final Map<String, FlatSVGIcon> CACHE = new HashMap<>();

    private Icons() {}

    static FlatSVGIcon get(String name, Color color) {
        String key = name + color.getRGB();
        return CACHE.computeIfAbsent(key, k -> {
            URL url = Icons.class.getResource("/icons/" + name + ".svg");
            if (url == null) throw new IllegalStateException("缺少图标 icons/" + name + ".svg");
            FlatSVGIcon icon = new FlatSVGIcon(url);
            icon.setColorFilter(new FlatSVGIcon.ColorFilter(c -> color));
            return icon;
        });
    }
}
