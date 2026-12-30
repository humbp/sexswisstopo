package org.hwyl.sexytopo.model.sketch;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * The gallery that is being drawn on: the one that holds the active station. New drawings are tied
 * to it, whatever they are drawn beside, the drawings of the other galleries are shown faintly and
 * cannot be changed by mistake. A survey with a single gallery has no active one, as there is
 * nothing to tell apart.
 */
public final class ActiveGallery {

    /** How solid the galleries that are not active are drawn, as a percentage. */
    public static final int INACTIVE_OPACITY = 30;

    private static final ActiveGallery NONE =
            new ActiveGallery(Collections.<String, String>emptyMap(), null, null);

    private final Map<String, String> stationGalleries;
    private final String main;
    private final String active;

    private ActiveGallery(Map<String, String> stationGalleries, String main, String active) {
        this.stationGalleries = stationGalleries;
        this.main = main;
        this.active = active;
    }

    /** The active gallery of a survey now, which is none if it has only one gallery. */
    public static ActiveGallery of(Survey survey) {
        List<String> galleries = GalleryUnderlay.getGalleryNames(survey);
        Station station = survey.getActiveStation();
        if (galleries.size() < 2 || station == null) {
            return NONE;
        }
        Map<String, String> stationGalleries = GalleryUnderlay.getStationGalleries(survey);
        String active = stationGalleries.get(station.getName());
        if (active == null) {
            return NONE;
        }
        return new ActiveGallery(stationGalleries, galleries.get(0), active);
    }

    /** The name of the first station of the active gallery, or null if there is none. */
    public String getName() {
        return active;
    }

    public boolean exists() {
        return active != null;
    }

    /**
     * The gallery a detail belongs to. One that is not tied to any station, or to one that is gone,
     * belongs to the main gallery.
     */
    public String galleryOf(SketchDetail detail) {
        String layer = detail.getLayer();
        String gallery = layer == null ? null : stationGalleries.get(layer);
        return gallery == null ? main : gallery;
    }

    /** Whether a detail may be changed: always, if there is no active gallery. */
    public boolean isEditable(SketchDetail detail) {
        return active == null
                || detail instanceof CrossSectionDetail
                || active.equals(galleryOf(detail));
    }
}
