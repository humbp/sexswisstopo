package org.hwyl.sexytopo.control.sketch;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import androidx.core.content.ContextCompat;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.geometry.Space2DUtils;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Line;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.LegFilter;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Overrides parent provide a slightly more minimal editing experience for the cross-section sketch
 * view.
 */
public class CrossSectionView extends SketchView {

    /** Fraction of the smaller screen dimension that the longest splay should occupy. */
    private static final float AUTO_FIT_SCREEN_FRACTION = 0.4f;

    /** Fallback zoom when there are no splays to measure. */
    private static final float DEFAULT_FALLBACK_ZOOM = 60.0f;

    /**
     * Which stations' splays are shown in a cross-section on a leg: the first station (upstream),
     * the second (downstream), both, or neither, to see only what has been drawn.
     */
    public enum StationFilter {
        BOTH,
        UPSTREAM,
        DOWNSTREAM,
        NONE;

        boolean showsUpstream() {
            return this == BOTH || this == UPSTREAM;
        }

        boolean showsDownstream() {
            return this == BOTH || this == DOWNSTREAM;
        }
    }

    private boolean autoFitted = false;

    private CrossSection crossSection = null;

    private StationFilter stationFilter = StationFilter.BOTH;

    private CrossSection.Orientation orientation = CrossSection.Orientation.VERTICAL;

    // Decides which legs count as being in the plane of the section (and so are drawn solid). A
    // vertical section is judged by the direction of its splays across the passage; a horizontal
    // one by how level they are.
    private Projection2D legPlaneProjection = Projection2D.CROSS_SECTION;

    public CrossSectionView(Context context, AttributeSet attrs) {
        super(context, attrs);
        surveyDataRenderer.setSplayEndDotted(true);
    }

    /** Tells the view which cross-section is being edited, so it can show it appropriately. */
    public void setCrossSection(CrossSection crossSection) {
        this.crossSection = crossSection;
        this.orientation = crossSection.getOrientation();
        this.legPlaneProjection = crossSection.getProjectionType();
        invalidate();
    }

    /** Chooses whose splays are shown, for a cross-section on a leg. */
    public void setStationFilter(StationFilter filter) {
        this.stationFilter = filter;
        invalidate();
    }

    public StationFilter getStationFilter() {
        return stationFilter;
    }

    /**
     * For a cross-section on a leg, draws the splays of each station that is chosen in its own
     * colour, so that they can be told apart. Any other cross-section is drawn as usual.
     */
    @Override
    protected void drawSurveyData(Survey survey, Canvas canvas, Space<Coord2D> space, int alpha) {
        if (crossSection == null
                || !crossSection.isOnLeg()
                || crossSection.getCentreLeg() == null) {
            super.drawSurveyData(survey, canvas, space, alpha);
            return;
        }
        Station upstream = crossSection.getStation();
        Station downstream = crossSection.getToStation();
        if (stationFilter.showsUpstream()) {
            drawStationSplays(canvas, survey, upstream, R.color.cross_section_upstream, alpha);
        }
        if (stationFilter.showsDownstream()) {
            drawStationSplays(canvas, survey, downstream, R.color.cross_section_downstream, alpha);
        }
    }

    private void drawStationSplays(
            Canvas canvas, Survey survey, Station station, int colourResource, int alpha) {
        Space<Coord2D> space = crossSection.getProjectionOf(station);
        int colour = ContextCompat.getColor(getContext(), colourResource);
        surveyDataRenderer.drawLegs(canvas, space, alpha, this::isLegInPlane, colour);
        surveyDataRenderer.drawStations(canvas, survey, space, alpha, null);
    }

    /** A horizontal section is drawn like the plan, with north at the top, so it has a compass. */
    @Override
    public boolean hasCompass() {
        return orientation == CrossSection.Orientation.HORIZONTAL;
    }

    @Override
    protected boolean isLegInPlane(Leg leg) {
        return legPlaneProjection.isLegInPlane(leg);
    }

    @Override
    public void checkForChangedSurvey() {
        if (getWidth() > 0 && getHeight() > 0) {
            if (!autoFitted) {
                autoFitZoom();
                autoFitted = true;
            }
            centreViewOnSurveyPoint(Coord2D.ORIGIN);
        }
    }

    /**
     * Pick a zoom level so the longest splay in the projection occupies AUTO_FIT_SCREEN_FRACTION of
     * the smaller screen dimension.
     */
    private void autoFitZoom() {
        if (state.getProjection() == null) {
            return;
        }
        float longestSplay = 0f;
        for (Line<Coord2D> line : state.getProjection().getLegLines(LegFilter.SPLAYS)) {
            float length = Space2DUtils.getDistance(line.getStart(), line.getEnd());
            if (length > longestSplay) {
                longestSplay = length;
            }
        }
        if (longestSplay <= 0f) {
            setZoom(DEFAULT_FALLBACK_ZOOM);
            return;
        }
        float smallerScreenDim = Math.min(getWidth(), getHeight());
        float targetPixels = smallerScreenDim * AUTO_FIT_SCREEN_FRACTION;
        setZoom(targetPixels / longestSplay);
    }

    /** A cross-section is drawn on its own, without the surveys linked to its survey. */
    @Override
    protected boolean areConnectedSurveysShown() {
        return false;
    }

    @SuppressLint("DrawAllocation")
    @Override
    protected void onDraw(Canvas canvas) {
        updateViewBounds();

        drawGrid(canvas);
        drawSurvey(canvas);
        drawToolFeedback(canvas);
        drawLegend(canvas);
    }

    protected ViewContext getViewContext() {
        return ViewContext.CROSS_SECTION;
    }
}
