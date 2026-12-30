package org.hwyl.sexytopo.control.io.thirdparty.svg.template;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Changes to the text of a template SVG: filling in its fields, moving its cartouche, scale, north
 * arrow and legend to suit a paper format, and putting layers into it. The template is handled as
 * text, so what it holds that is not touched here stays as the user made it.
 */
public final class TemplateSvg {

    private static final Pattern GROUP_TAG = Pattern.compile("<g\\b[^>]*?(/?)>|</g>");
    private static final Pattern ELEMENT_TAG =
            Pattern.compile("<(/?)([a-zA-Z][\\w:-]*)(?:[^>\"']|\"[^\"]*\"|'[^']*')*?(/?)>");
    private static final Pattern TEXT_ELEMENT =
            Pattern.compile(
                    "<text\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*?\\sid=\"([^\"]+)\"(?:[^>\"']|\"[^\"]*\"|'[^']*')*?>"
                        + "([\\s\\S]*?)</text>");

    private TemplateSvg() {}

    /** A group found in the SVG: where its opening tag starts and where its content is. */
    static final class Group {
        final int start;
        final int bodyStart;
        final int bodyEnd;
        final int end;

        Group(int start, int bodyStart, int bodyEnd, int end) {
            this.start = start;
            this.bodyStart = bodyStart;
            this.bodyEnd = bodyEnd;
            this.end = end;
        }
    }

    /** A text of the template that has an id, and what it says, which a field can be put in. */
    public static final class TextField {
        public final String id;
        public final String content;

        TextField(String id, String content) {
            this.id = id;
            this.content = content;
        }
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.3f", value);
        return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
    }

    /** The group with an id, or null if there is none. */
    static Group findGroup(String svg, String id) {
        Matcher open =
                Pattern.compile(
                                "<g\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*?\\sid=\""
                                        + Pattern.quote(id)
                                        + "\"(?:[^>\"']|\"[^\"]*\"|'[^']*')*?(/?)>")
                        .matcher(svg);
        if (!open.find()) {
            return null;
        }
        if (!open.group(1).isEmpty()) {
            return new Group(open.start(), open.end(), open.end(), open.end());
        }
        int depth = 1;
        Matcher tags = GROUP_TAG.matcher(svg);
        int from = open.end();
        while (tags.find(from)) {
            if (tags.group().equals("</g>")) {
                depth--;
            } else if (tags.group(1).isEmpty()) {
                depth++;
            }
            if (depth == 0) {
                return new Group(open.start(), open.end(), tags.start(), tags.end());
            }
            from = tags.end();
        }
        return null;
    }

    /** The elements at the top level of a piece of SVG. */
    static List<String> children(String fragment) {
        List<String> elements = new ArrayList<>();
        int depth = 0;
        int start = 0;
        Matcher tags = ELEMENT_TAG.matcher(fragment);
        while (tags.find()) {
            boolean closing = !tags.group(1).isEmpty();
            boolean selfClosing = !tags.group(3).isEmpty();
            if (!closing && depth == 0) {
                start = tags.start();
            }
            if (closing) {
                depth--;
            } else if (!selfClosing) {
                depth++;
            }
            if (depth == 0) {
                elements.add(fragment.substring(start, tags.end()));
            }
        }
        return elements;
    }

    /** Replace what a group holds. Returns the SVG unchanged if there is no such group. */
    static String replaceGroupBody(String svg, String id, String body) {
        Group group = findGroup(svg, id);
        if (group == null || group.bodyStart == group.bodyEnd && group.end == group.bodyEnd) {
            return svg;
        }
        return svg.substring(0, group.bodyStart)
                + "\n"
                + body
                + "\n"
                + svg.substring(group.bodyEnd);
    }

    /** Every text that has an id, with what it says, for choosing which one a field goes in. */
    public static List<TextField> findTexts(String svg) {
        List<TextField> fields = new ArrayList<>();
        Matcher matcher = TEXT_ELEMENT.matcher(svg);
        while (matcher.find()) {
            String content = matcher.group(2).replaceAll("<[^>]*>", "").replaceAll("\\s+", " ");
            fields.add(new TextField(matcher.group(1), unescape(content.trim())));
        }
        return fields;
    }

    private static String unescape(String text) {
        return text.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&amp;", "&");
    }

    /**
     * Put a value in the text with an id. If the text has lines of its own they are reduced to the
     * first, which keeps its place. Returns the SVG unchanged if there is no such text.
     */
    public static String setText(String svg, String textId, String value) {
        Matcher matcher = TEXT_ELEMENT.matcher(svg);
        while (matcher.find()) {
            if (!matcher.group(1).equals(textId)) {
                continue;
            }
            String body = matcher.group(2);
            String replacement;
            int tspan = body.indexOf("<tspan");
            if (tspan < 0) {
                replacement = escape(value);
            } else {
                int tagEnd = body.indexOf('>', tspan);
                int tspanEnd = body.indexOf("</tspan>", tagEnd);
                if (tagEnd < 0 || tspanEnd < 0) {
                    replacement = escape(value);
                } else {
                    replacement = body.substring(0, tagEnd + 1) + escape(value) + "</tspan>";
                }
            }
            return svg.substring(0, matcher.start(2)) + replacement + svg.substring(matcher.end(2));
        }
        return svg;
    }

    /** Take the groups whose ids match out of the SVG, with all they hold. */
    public static String removeGroups(String svg, Pattern idPattern) {
        Matcher ids =
                Pattern.compile("<g\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*?\\sid=\"([^\"]+)\"")
                        .matcher(svg);
        List<String> matching = new ArrayList<>();
        while (ids.find()) {
            if (idPattern.matcher(ids.group(1)).matches()) {
                matching.add(ids.group(1));
            }
        }
        for (String id : matching) {
            Group group = findGroup(svg, id);
            if (group != null) {
                svg = svg.substring(0, group.start) + svg.substring(group.end);
            }
        }
        return svg;
    }

    /** Put definitions, such as patterns and symbols, into the SVG. */
    public static String addDefinitions(String svg, String definitions) {
        if (definitions.isEmpty()) {
            return svg;
        }
        int close = svg.indexOf("</defs>");
        if (close >= 0) {
            return svg.substring(0, close) + definitions + "\n" + svg.substring(close);
        }
        Matcher root = Pattern.compile("<svg\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*?>").matcher(svg);
        if (!root.find()) {
            return svg;
        }
        return svg.substring(0, root.end())
                + "\n<defs>\n"
                + definitions
                + "\n</defs>"
                + svg.substring(root.end());
    }

    /** Put layers at the end of the SVG, so they are drawn over what the template holds. */
    public static String addLayers(String svg, String layers) {
        int close = svg.lastIndexOf("</svg>");
        if (close < 0) {
            return svg;
        }
        return svg.substring(0, close) + layers + "\n" + svg.substring(close);
    }

    /**
     * The page size, in millimetres, as the width and height of the SVG, or the A3 landscape of the
     * AGN template if it does not say.
     */
    public static float[] pageSize(String svg) {
        Matcher root = Pattern.compile("<svg\\b(?:[^>\"']|\"[^\"]*\"|'[^']*')*?>").matcher(svg);
        if (root.find()) {
            String tag = root.group();
            float[] box = viewBox(tag);
            if (box != null) {
                return new float[] {box[2], box[3]};
            }
        }
        return new float[] {420, 297};
    }

    private static float[] viewBox(String tag) {
        Matcher matcher = Pattern.compile("viewBox=\"([^\"]+)\"").matcher(tag);
        if (!matcher.find()) {
            return null;
        }
        String[] parts = matcher.group(1).trim().split("[ ,]+");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new float[] {
                Float.parseFloat(parts[0]),
                Float.parseFloat(parts[1]),
                Float.parseFloat(parts[2]),
                Float.parseFloat(parts[3])
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Change the frame, cartouche, scale, north arrow and legend of the A3 landscape AGN template
     * to suit another paper format.
     */
    public static String formatPage(String svg, PaperFormat format) {
        if (format == PaperFormat.A3_LANDSCAPE) {
            return svg;
        }
        float width = format.getWidth();
        float height = format.getHeight();
        svg =
                svg.replace("width=\"420mm\"", "width=\"" + number(width) + "mm\"")
                        .replace("height=\"297mm\"", "height=\"" + number(height) + "mm\"")
                        .replace(
                                "viewBox=\"0 0 420 297\"",
                                "viewBox=\"0 0 " + number(width) + " " + number(height) + "\"");

        float right = format.getCartoucheRight();
        float bottom = format.getCartoucheBottom();
        float cartoucheTop = bottom - 42;

        List<String> frame = new ArrayList<>();
        frame.add(
                "<rect x=\"10\" y=\"10\" width=\""
                        + number(width - 20)
                        + "\" height=\""
                        + number(height - 20)
                        + "\" fill=\"none\" stroke=\"#000000\" stroke-width=\"0.7\"/>");
        if (format == PaperFormat.A4_PORTRAIT) {
            frame.add(line(10, 245, 200, 245));
            frame.add(line(10, 205, 200, 205));
            frame.add(line(97, 205, 97, 245));
        } else {
            frame.add(line(10, cartoucheTop, right, cartoucheTop));
            if (format == PaperFormat.A4_LANDSCAPE) {
                frame.add(line(184, 10, 184, 52));
                frame.add(line(184, 52, 287, 52));
            } else {
                frame.add(line(184, 326, 287, 326));
                frame.add(line(184, 326, 184, 368));
            }
        }
        svg = replaceGroupBody(svg, "calque-0-1", join(frame));

        Group cartouche = findGroup(svg, "calque-0-2");
        if (cartouche != null) {
            String body = svg.substring(cartouche.bodyStart, cartouche.bodyEnd);
            svg =
                    replaceGroupBody(
                            svg,
                            "calque-0-2",
                            "<g transform=\"translate("
                                    + number(right - 410)
                                    + ","
                                    + number(bottom - 287)
                                    + ")\">"
                                    + body
                                    + "</g>");
        }

        Group notes = findGroup(svg, "calque-0-3");
        if (notes != null) {
            String body = svg.substring(notes.bodyStart, notes.bodyEnd);
            List<String> north = new ArrayList<>();
            List<String> legend = new ArrayList<>();
            for (String element : children(body)) {
                Matcher id = Pattern.compile("\\sid=\"([^\"]+)\"").matcher(element);
                String name = id.find() ? id.group(1) : "";
                if (name.equals("path95") || name.equals("path96")) {
                    continue;
                }
                if (name.matches("path9[34]|text9[34]|text8[3-9]|rect(89|9[0-3])")) {
                    north.add(element);
                } else {
                    legend.add(element);
                }
            }
            svg =
                    replaceGroupBody(
                            svg,
                            "calque-0-3",
                            "<g transform=\"translate("
                                    + number(format.getNorthShiftX())
                                    + ","
                                    + number(format.getNorthShiftY())
                                    + ")\">"
                                    + join(north)
                                    + "</g>\n<g transform=\"translate("
                                    + number(format.getLegendX() - 121)
                                    + ","
                                    + number(format.getLegendY() - 245)
                                    + ")\">"
                                    + join(legend)
                                    + "</g>");
        }
        return svg;
    }

    private static String line(float x1, float y1, float x2, float y2) {
        return "<path d=\"M "
                + number(x1)
                + ","
                + number(y1)
                + " L "
                + number(x2)
                + ","
                + number(y2)
                + "\" fill=\"none\" stroke=\"#000000\" stroke-width=\"0.35\""
                + " stroke-linecap=\"round\"/>";
    }

    private static String join(List<String> parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(part);
        }
        return text.toString();
    }
}
