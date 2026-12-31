package org.hwyl.sexytopo.control.io.thirdparty.kml;

import android.content.Context;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.hwyl.sexytopo.R;
import org.hwyl.sexytopo.control.io.translation.SingleFileExporter;
import org.hwyl.sexytopo.control.map.SwissGrid;
import org.hwyl.sexytopo.model.geometry.Coord2D;
import org.hwyl.sexytopo.model.geometry.Coord3D;
import org.hwyl.sexytopo.model.geometry.Projection2D;
import org.hwyl.sexytopo.model.geometry.Space;
import org.hwyl.sexytopo.model.sketch.LineDetail;
import org.hwyl.sexytopo.model.survey.CaveCoordinates;
import org.hwyl.sexytopo.model.survey.Leg;
import org.hwyl.sexytopo.model.survey.Station;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * Writes the cave on the map: the walls of the plan, as polygons where they close, and the line of
 * the survey. The file can be imported into map.geo.admin.ch, the map of swisstopo, or into any
 * program that reads KML. It needs the coordinates of the first station to place the cave.
 */
public class KmlExporter extends SingleFileExporter {

    private static final String MIME_TYPE = "application/vnd.google-earth.kml+xml";

    @Override
    public void run(Context context, Survey survey) throws IOException {
        if (!survey.hasCoordinates()) {
            throw new IOException(context.getString(R.string.kml_needs_coordinates));
        }
        super.run(context, survey);
    }

    @Override
    public String getContent(Survey survey) {
        CaveCoordinates cave = survey.getCoordinates();
        Space<Coord3D> space = Projection2D.PLAN.transform(survey);
        Coord3D start = space.getStationMap().get(survey.getOrigin());
        Coord2D origin = Projection2D.PLAN.project(start == null ? Coord3D.ORIGIN : start);

        StringBuilder kml = new StringBuilder();
        kml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        kml.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n");
        String caveName = survey.getCaveName().isEmpty() ? survey.getName() : survey.getCaveName();
        kml.append("<name>").append(escape(caveName)).append("</name>\n");
        kml.append(
                "<Style id=\"wall\"><LineStyle><color>ff0000ff</color><width>2</width></LineStyle>"
                        + "<PolyStyle><color>400000ff</color></PolyStyle></Style>\n");
        kml.append(
                "<Style id=\"centre\"><LineStyle><color>ff00a5ff</color><width>2</width>"
                        + "</LineStyle></Style>\n");

        appendEntrance(kml, survey, cave);
        appendWalls(kml, survey, cave, origin);
        appendCentreLine(kml, survey, cave, space, start);

        kml.append("</Document>\n</kml>\n");
        return kml.toString();
    }

    private void appendEntrance(StringBuilder kml, Survey survey, CaveCoordinates cave) {
        kml.append("<Placemark><name>")
                .append(escape(survey.getOrigin().getName()))
                .append("</name><Point><coordinates>")
                .append(position(cave.getEast(), cave.getNorth()))
                .append("</coordinates></Point></Placemark>\n");
    }

    private void appendWalls(
            StringBuilder kml, Survey survey, CaveCoordinates cave, Coord2D origin) {
        kml.append("<Folder><name>Walls</name>\n");
        for (LineDetail line : survey.getPlanSketch().getLineDetails()) {
            if (!line.getLineType().isWall() || line.getPath().size() < 2) {
                continue;
            }
            boolean isClosed = line.isClosed();
            kml.append("<Placemark><name>wall</name><styleUrl>#wall</styleUrl>");
            kml.append(isClosed ? "<Polygon><outerBoundaryIs><LinearRing>" : "<LineString>");
            kml.append("<coordinates>");
            for (Coord2D point : line.getPath()) {
                kml.append(position(cave, origin, point)).append(' ');
            }
            if (isClosed) {
                kml.append(position(cave, origin, line.getPath().get(0)));
            }
            kml.append("</coordinates>");
            kml.append(isClosed ? "</LinearRing></outerBoundaryIs></Polygon>" : "</LineString>");
            kml.append("</Placemark>\n");
        }
        kml.append("</Folder>\n");
    }

    private void appendCentreLine(
            StringBuilder kml,
            Survey survey,
            CaveCoordinates cave,
            Space<Coord3D> space,
            Coord3D start) {
        kml.append("<Folder><name>Centre line</name>\n");
        if (start != null) {
            List<Station> stations = survey.getAllStations();
            for (Station station : stations) {
                Coord3D from = space.getStationMap().get(station);
                for (Leg leg : station.getOnwardLegs()) {
                    Coord3D to =
                            leg.hasDestination()
                                    ? space.getStationMap().get(leg.getDestination())
                                    : null;
                    if (from == null || to == null) {
                        continue;
                    }
                    kml.append("<Placemark><styleUrl>#centre</styleUrl><LineString><coordinates>")
                            .append(
                                    position(
                                            cave.getEast() + (from.x - start.x),
                                            cave.getNorth() + (from.y - start.y)))
                            .append(' ')
                            .append(
                                    position(
                                            cave.getEast() + (to.x - start.x),
                                            cave.getNorth() + (to.y - start.y)))
                            .append("</coordinates></LineString></Placemark>\n");
                }
            }
        }
        kml.append("</Folder>\n");
    }

    /** A point of the plan, as longitude and latitude: the plan has north where y decreases. */
    static String position(CaveCoordinates cave, Coord2D origin, Coord2D point) {
        return position(
                cave.getEast() + (point.x - origin.x), cave.getNorth() - (point.y - origin.y));
    }

    static String position(double east, double north) {
        return String.format(
                Locale.ROOT,
                "%.7f,%.7f",
                SwissGrid.toLongitude(east, north),
                SwissGrid.toLatitude(east, north));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    public String getFileExtension() {
        return "kml";
    }

    @Override
    public String getMimeType() {
        return MIME_TYPE;
    }

    @Override
    public String getExportTypeName(Context context) {
        return context.getString(R.string.third_party_kml);
    }

    @Override
    protected String getExportDirectoryName() {
        return "kml";
    }
}
