package org.hwyl.sexytopo.control.activity;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.sketch.CrossSectionLabels;
import org.hwyl.sexytopo.control.sketch.CrossSectionView;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.CrossSection;
import org.hwyl.sexytopo.model.sketch.CrossSectionDetail;
import org.hwyl.sexytopo.model.sketch.Sketch;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

public class CrossSectionActivity extends SketchActivity {

    public static final String EXTRA_STATION_NAME = "crossSectionStationName";

    /**
     * Abbreviation of the projection whose sketch holds the cross-section being edited. Optional:
     * if it is missing the plan sketch is assumed.
     */
    public static final String EXTRA_PROJECTION = "crossSectionProjection";

    /** The second station of a cross-section on a leg. Missing for one at a station. */
    public static final String EXTRA_TO_STATION_NAME = "crossSectionToStationName";

    /** Which cross-section to open, as there can be several at one station or on one leg. */
    public static final String EXTRA_DETAIL_ID = "crossSectionDetailId";

    // how much of its colour a chosen station button is tinted with

    private Station station;
    private Sketch parentSketch;
    private CrossSectionDetail originalDetail;
    private Sketch workingSketch;

    @Override
    public void setContentView(int layoutResID) {
        // Intercept the base-class content view so the cross-section editor uses a layout
        // wired to a CrossSectionView instead of the full SketchView.
        if (layoutResID == R.layout.activity_sketch) {
            super.setContentView(R.layout.activity_cross_section);
        } else {
            super.setContentView(layoutResID);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Bundle extras = getIntent().getExtras();
        String stationName = (extras == null) ? null : extras.getString(EXTRA_STATION_NAME);
        String projectionAbbreviation =
                (extras == null) ? null : extras.getString(EXTRA_PROJECTION);

        Survey survey = getSurvey();
        if (stationName == null || survey == null) {
            finish();
            return;
        }

        station = survey.getStationByName(stationName);
        if (station == null) {
            finish();
            return;
        }

        String toStationName = extras.getString(EXTRA_TO_STATION_NAME);
        Station toStation = toStationName == null ? null : survey.getStationByName(toStationName);

        parentSketch = getParentSketch(survey, projectionAbbreviation);
        originalDetail = findDetailById(extras.getString(EXTRA_DETAIL_ID));
        if (originalDetail == null) {
            originalDetail =
                    toStation == null
                            ? parentSketch.getCrossSectionDetail(station)
                            : parentSketch.getCrossSectionDetail(station, toStation);
        }
        if (originalDetail == null) {
            finish();
            return;
        }

        workingSketch = buildWorkingSketch(originalDetail.getSketch());

        CrossSectionView sketchView = findViewById(R.id.sketchView);
        Space<Coord2D> projection = originalDetail.getCrossSection().getProjection();
        sketchView.setProjection(projection);
        sketchView.setCrossSection(originalDetail.getCrossSection());

        setTitle(
                CrossSectionLabels.getTitleResource(
                        originalDetail.getCrossSection().getOrientation()));

        setUpStationFilter(sketchView, originalDetail.getCrossSection());
    }

    /**
     * For a cross-section on a leg, shows the buttons that choose whose splays are drawn: those of
     * the first station (upstream), the second (downstream), both or neither. A cross-section at a
     * station has only its own splays, so has nothing to choose.
     */
    private void setUpStationFilter(CrossSectionView sketchView, CrossSection crossSection) {
        View bar = findViewById(R.id.stationFilterBar);
        if (bar == null || !crossSection.isOnLeg()) {
            return;
        }
        bar.setVisibility(View.VISIBLE);

        int upstreamColour = ContextCompat.getColor(this, R.color.cross_section_upstream);
        int downstreamColour = ContextCompat.getColor(this, R.color.cross_section_downstream);

        Button upstream = findViewById(R.id.buttonStationsUpstream);
        upstream.setText(
                getString(R.string.xsection_filter_upstream, crossSection.getStation().getName()));
        upstream.setTextColor(upstreamColour);
        Button downstream = findViewById(R.id.buttonStationsDownstream);
        downstream.setText(
                getString(
                        R.string.xsection_filter_downstream,
                        crossSection.getToStation().getName()));
        downstream.setTextColor(downstreamColour);

        upstream.setOnClickListener(
                view -> chooseStationFilter(sketchView, CrossSectionView.StationFilter.UPSTREAM));
        downstream.setOnClickListener(
                view -> chooseStationFilter(sketchView, CrossSectionView.StationFilter.DOWNSTREAM));
        findViewById(R.id.buttonStationsBoth)
                .setOnClickListener(
                        view ->
                                chooseStationFilter(
                                        sketchView, CrossSectionView.StationFilter.BOTH));
        findViewById(R.id.buttonStationsNone)
                .setOnClickListener(
                        view ->
                                chooseStationFilter(
                                        sketchView, CrossSectionView.StationFilter.NONE));
        showStationFilterSelection(sketchView.getStationFilter());
    }

    private void chooseStationFilter(
            CrossSectionView sketchView, CrossSectionView.StationFilter filter) {
        sketchView.setStationFilter(filter);
        showStationFilterSelection(filter);
    }

    /**
     * Marks the button of the choice made: filled with the colour of the splays it shows, in white,
     * while the others show their colour on a plain background, so the choice reads at a glance.
     */
    private void showStationFilterSelection(CrossSectionView.StationFilter filter) {
        int upstreamColour = ContextCompat.getColor(this, R.color.cross_section_upstream);
        int downstreamColour = ContextCompat.getColor(this, R.color.cross_section_downstream);
        int neutralColour = ContextCompat.getColor(this, R.color.modeTileText);
        styleFilterButton(
                R.id.buttonStationsUpstream,
                upstreamColour,
                filter == CrossSectionView.StationFilter.UPSTREAM);
        styleFilterButton(
                R.id.buttonStationsDownstream,
                downstreamColour,
                filter == CrossSectionView.StationFilter.DOWNSTREAM);
        styleFilterButton(
                R.id.buttonStationsBoth,
                neutralColour,
                filter == CrossSectionView.StationFilter.BOTH);
        styleFilterButton(
                R.id.buttonStationsNone,
                neutralColour,
                filter == CrossSectionView.StationFilter.NONE);
    }

    private void styleFilterButton(int buttonId, int colour, boolean isSelected) {
        Button button = findViewById(buttonId);
        button.setBackgroundColor(isSelected ? colour : Color.TRANSPARENT);
        button.setTextColor(isSelected ? Color.WHITE : colour);
    }

    /** The sketch the cross-section lives in: elevation if asked for, otherwise the plan. */
    private static Sketch getParentSketch(Survey survey, String projectionAbbreviation) {
        Projection2D projection = Projection2D.fromAbbreviation(projectionAbbreviation);
        if (projection == Projection2D.EXTENDED_ELEVATION) {
            return survey.getElevationSketch();
        }
        return survey.getPlanSketch();
    }

    private static Sketch buildWorkingSketch(Sketch source) {
        Sketch working = new Sketch(source);
        return working;
    }

    @Override
    public Sketch getSketch(Survey survey) {
        return workingSketch != null ? workingSketch : new Sketch();
    }

    @Override
    public Space<Coord2D> getProjection(Survey survey) {
        if (originalDetail != null) {
            return originalDetail.getCrossSection().getProjection();
        }
        return super.getProjection(survey);
    }

    @Override
    public Projection2D getProjectionType() {
        return Projection2D.CROSS_SECTION;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.cross_section, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        // The cross-section menu is a minimal Done/Cancel menu; skip the base class's
        // preparation which assumes the full survey menu (device submenu, dev tools, etc.).
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.action_cross_section_done) {
            commitAndFinish();
            return true;
        } else if (itemId == R.id.action_cross_section_cancel) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private CrossSectionDetail findDetailById(String id) {
        if (id == null) {
            return null;
        }
        for (CrossSectionDetail detail : parentSketch.getCrossSectionDetails()) {
            if (id.equals(detail.getId())) {
                return detail;
            }
        }
        return null;
    }

    private void commitAndFinish() {
        if (originalDetail == null || workingSketch == null) {
            finish();
            return;
        }

        Sketch persistedSubSketch = new Sketch(workingSketch);

        // Mutate the live detail in place rather than swapping in a new instance: this keeps the
        // detail's identity stable so the plan's undo/redo stacks don't end up referencing a
        // stale copy. The editor owns its own undo, so committing is not undoable in the parent.
        originalDetail.setSketch(persistedSubSketch);
        parentSketch.setSaved(false);
        finish();
    }

    @Override
    public void onNewCrossSection(Station station) {
        // No-op: cross-section editor does not allow nesting cross-sections.
    }

    @Override
    public void onNewHorizontalCrossSection(Station station) {
        // No-op: cross-section editor does not allow nesting cross-sections.
    }
}
