package org.hwyl.sexytopo.control.sketch;

import org.hwyl.sexytopo.model.sketch.SketchDetail;

/**
 * The piece of the drawing a tap has made active, which the tools of the modify menu all work on,
 * so that it stays active as the tool changes.
 */
final class ActiveDetail {

    private SketchDetail detail;

    SketchDetail get() {
        return detail;
    }

    void set(SketchDetail detail) {
        this.detail = detail;
    }

    void clear() {
        detail = null;
    }
}
