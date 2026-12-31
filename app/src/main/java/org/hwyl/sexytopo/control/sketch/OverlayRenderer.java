package org.hwyl.sexytopo.control.sketch;

import static org.hwyl.sexytopo.control.sketch.ScreenUnits.dpToPixels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import androidx.core.content.ContextCompat;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.preferences.GeneralPreferences;
import org.hwyl.sexytopo.control.preferences.LengthUnit;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.util.TextTools;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.sketch.Colour;
import org.hwyl.sexytopo.model.sketch.SketchTool;
import org.hwyl.sexytopo.model.survey.Station;

/**
 * Draws what sits on the screen rather than in the cave: the grid behind the survey, and in front
 * of it the legend (survey name, length, depth and a scale bar) and debugging info.
 */
class OverlayRenderer {

    private static final int BOX_SIZE = 10; // every grid box is 10 units square
    private static final int LEGEND_SIZE = 18;
    private static final int LEGEND_TICK_SIZE_DP = 5;
    private static final int ACTIVE_STATION_MARGIN_DP = 12;
    private static final int ACTIVE_STATION_MINIMUM_DP = 56;
    private static final int ACTIVE_STATION_TEXT_DP = 16;

    private final Viewport viewport;
    private final SketchState state;

    private final Paint legendPaint = new Paint();
    private final Paint gridPaint = new Paint();

    private final Paint activeStationOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeStationText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path activeStationTriangle = new Path();

    private float legendTickSizePx;

    private LengthUnit lengthUnit = LengthUnit.METRES;
    private String lengthUnitSymbol = "m";

    private float surveyLength = 0;
    private float surveyHeight = 0;

    OverlayRenderer(Viewport viewport, SketchState state) {
        this.viewport = viewport;
        this.state = state;
    }

    /** Set the paints up from the theme and current preferences. */
    void initialise(Context context) {

        SketchPaints.applyAntiAliasPreference(legendPaint);

        int gridColour = ContextCompat.getColor(context, R.color.grid);
        gridPaint.setColor(gridColour);

        SketchPaints.setUpLegendPaint(context, legendPaint);

        legendTickSizePx = dpToPixels(LEGEND_TICK_SIZE_DP);

        activeStationOutline.setStyle(Paint.Style.STROKE);
        activeStationOutline.setStrokeJoin(Paint.Join.ROUND);
        activeStationOutline.setStrokeWidth(dpToPixels(3));
        activeStationOutline.setColor(Color.RED);
        activeStationText.setColor(Color.RED);
        activeStationText.setTextAlign(Paint.Align.CENTER);
        activeStationText.setFakeBoldText(true);

        lengthUnit = GeneralPreferences.getLengthUnit();
        lengthUnitSymbol = context.getString(lengthUnit.getSymbolStringId());
    }

    /** The survey's length and vertical range, as shown in the legend. */
    void setStats(float surveyLength, float surveyHeight) {
        this.surveyLength = surveyLength;
        this.surveyHeight = surveyHeight;
    }

    void drawGrid(Canvas canvas, int width, int height) {
        if (!SketchPreferences.Toggle.SHOW_GRID.isOn()) {
            return;
        }

        float viewOffsetX = viewport.getOffsetX();
        float viewOffsetY = viewport.getOffsetY();
        float viewScale = viewport.getScale();
        Coord2D topLeft = viewport.getTopLeftOnSurvey();
        Coord2D bottomRight = viewport.getBottomRightOnSurvey();

        // the lines reach well beyond the view, so that they still cover it when it is turned
        float reach = Math.max(width, height) * 2f;
        float tickSizeInMetres = lengthUnit.toMetres(getMinorGridBoxSize());

        int firstX = (int) Math.floor(topLeft.x / tickSizeInMetres);
        int lastX = (int) Math.ceil(bottomRight.x / tickSizeInMetres);
        for (int n = firstX; n <= lastX; n++) {
            int xView = (int) ((n * tickSizeInMetres - viewOffsetX) * viewScale);
            gridPaint.setStrokeWidth(n % BOX_SIZE == 0 ? 3 : 1);
            canvas.drawLine(xView, -reach, xView, reach, gridPaint);
        }

        int firstY = (int) Math.floor(topLeft.y / tickSizeInMetres);
        int lastY = (int) Math.ceil(bottomRight.y / tickSizeInMetres);
        for (int n = firstY; n <= lastY; n++) {
            int yView = (int) ((n * tickSizeInMetres - viewOffsetY) * viewScale);
            gridPaint.setStrokeWidth(n % BOX_SIZE == 0 ? 3 : 1);
            canvas.drawLine(-reach, yView, reach, yView, gridPaint);
        }
    }

    /** The minor grid spacing in the chosen length unit, coarser as the view zooms out. */
    private int getMinorGridBoxSize() {

        float pixelsPerUnit = viewport.getScale() * lengthUnit.toMetres(1);
        if (pixelsPerUnit > 15) {
            return 1;
        } else if (pixelsPerUnit > 2) {
            return 10;
        } else {
            return 100;
        }
    }

    void drawLegend(Canvas canvas, int height) {

        String surveyLabel =
                state.getSurvey().getName()
                        + " L"
                        + TextTools.formatTo0dpWithComma(lengthUnit.fromMetres(surveyLength))
                        + " V"
                        + TextTools.formatTo0dpWithComma(lengthUnit.fromMetres(surveyHeight));

        float legendSize = legendPaint.getTextSize();
        float offsetX = legendSize * 1.25f;
        float offsetY = legendSize * 1.25f;
        float y = height - offsetY;
        float x = offsetX;
        canvas.drawText(surveyLabel, x, y, legendPaint);

        int minorGridSize = getMinorGridBoxSize();
        float scaleWidth = viewport.getScale() * lengthUnit.toMetres(minorGridSize);
        float scaleOffsetY = offsetY * 2;
        float scaleY = height - scaleOffsetY;
        legendPaint.setStyle(Paint.Style.STROKE);
        Path scalePath = new Path();
        scalePath.moveTo(x, scaleY - legendTickSizePx);
        scalePath.lineTo(x, scaleY);
        scalePath.lineTo(x + scaleWidth, scaleY);
        scalePath.lineTo(x + scaleWidth, scaleY - legendTickSizePx);
        canvas.drawPath(scalePath, legendPaint);
        legendPaint.setStyle(Paint.Style.FILL);
        String scaleLabel = minorGridSize + lengthUnitSymbol;
        canvas.drawText(scaleLabel, x + scaleWidth + 0.3f * legendSize, scaleY, legendPaint);
    }

    /**
     * Draw the active station at the top left, in a red outlined triangle (not filled), with its
     * number or name. It is the station that new legs are added to, so it is what the person needs
     * to see in the dark.
     */
    void drawActiveStation(Canvas canvas) {
        Station active = state.getSurvey() == null ? null : state.getSurvey().getActiveStation();
        if (active == null) {
            return;
        }
        String name = active.getName();

        float margin = dpToPixels(ACTIVE_STATION_MARGIN_DP);
        float minimumBase = dpToPixels(ACTIVE_STATION_MINIMUM_DP);
        activeStationText.setTextSize(dpToPixels(ACTIVE_STATION_TEXT_DP));
        float textWidth = activeStationText.measureText(name);

        // the text sits in the wide part of the triangle, so the triangle is wider than the text
        float base = Math.max(minimumBase, textWidth * 1.7f);
        float height = base * 0.87f;
        float left = margin;
        float top = margin;

        activeStationTriangle.rewind();
        activeStationTriangle.moveTo(left + base / 2, top);
        activeStationTriangle.lineTo(left + base, top + height);
        activeStationTriangle.lineTo(left, top + height);
        activeStationTriangle.close();
        canvas.drawPath(activeStationTriangle, activeStationOutline);

        float textBaseline = top + height - height * 0.18f;
        canvas.drawText(name, left + base / 2, textBaseline, activeStationText);
    }

    /**
     * Draw debugging info: how long the last frame took to draw, and a smoothed average, then the
     * zoom figures. The times cover building the frame on the UI thread, not the GPU rendering it.
     */
    void drawDebuggingInfo(Canvas canvas, int width, long lastDrawNanos, long averageDrawNanos) {
        float offsetX = width * 0.03f;
        float offsetY = LEGEND_SIZE * 2;

        String x = TextTools.formatTo2dp(viewport.getOffsetX());
        String y = TextTools.formatTo2dp(viewport.getOffsetY());
        String scale = TextTools.formatTo2dp(viewport.getScale());
        SketchTool tool = state.getSketchTool();
        Colour colour = state.getColour();
        Projection2D projection = state.getProjectionType();

        String[] lines = {
            "project=" + projection,
            "tool=" + tool + " colour=" + colour,
            "x=" + x + " y=" + y + " x" + scale,
            "draw="
                    + TextTools.formatTo2dp(lastDrawNanos / 1e6)
                    + "ms avg="
                    + TextTools.formatTo2dp(averageDrawNanos / 1e6)
                    + "ms"
        };

        // drawText doesn't break lines at a newline, so draw each line separately
        float lineHeight = legendPaint.descent() - legendPaint.ascent();
        float lineY = offsetY;
        for (String line : lines) {
            canvas.drawText(line, offsetX, lineY, legendPaint);
            lineY += lineHeight;
        }
    }
}
