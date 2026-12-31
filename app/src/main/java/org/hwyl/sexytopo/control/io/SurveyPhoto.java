package org.hwyl.sexytopo.control.io;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import androidx.documentfile.provider.DocumentFile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import org.hwyl.sexytopo.model.survey.Survey;

/**
 * The photo of a cave, kept in the folder of the survey as photo.jpg, scaled down so that it does
 * not weigh much when the survey is shared.
 */
public final class SurveyPhoto {

    private static final String NAME = "photo";
    private static final String FILE_NAME = NAME + ".jpg";
    private static final int LARGEST_SIDE = 1600;
    private static final int JPEG_QUALITY = 85;

    private SurveyPhoto() {}

    private static DocumentFile find(Context context, Survey survey) {
        if (survey.getUri() == null) {
            return null;
        }
        DocumentFile top = SurveyDirectory.TOP.get(survey).getDocumentFile(context);
        if (top == null) {
            return null;
        }
        for (DocumentFile file : top.listFiles()) {
            if (FILE_NAME.equals(file.getName())) {
                return file;
            }
        }
        return null;
    }

    public static boolean exists(Context context, Survey survey) {
        return find(context, survey) != null;
    }

    /** The photo, or null if there is none. */
    public static Bitmap load(Context context, Survey survey) {
        DocumentFile file = find(context, survey);
        if (file == null) {
            return null;
        }
        try (InputStream in = context.getContentResolver().openInputStream(file.getUri())) {
            return in == null ? null : BitmapFactory.decodeStream(in);
        } catch (IOException exception) {
            return null;
        }
    }

    /** Takes the picture at the address as the photo of the cave. */
    public static void save(Context context, Survey survey, Uri source) throws IOException {
        if (survey.getUri() == null) {
            throw new IOException("the survey has no folder");
        }
        Bitmap picture = scaledAndTurned(context.getContentResolver(), source);
        if (picture == null) {
            throw new IOException("not a picture");
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        picture.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, bytes);

        DocumentFile top = SurveyDirectory.TOP.get(survey).getDocumentFile(context);
        DocumentFile old = find(context, survey);
        if (old != null) {
            old.delete();
        }
        DocumentFile file = top.createFile("image/jpeg", NAME);
        if (file == null) {
            throw new IOException("could not make the file of the photo");
        }
        try (OutputStream out = context.getContentResolver().openOutputStream(file.getUri())) {
            if (out == null) {
                throw new IOException("could not write the photo");
            }
            out.write(bytes.toByteArray());
        }
    }

    public static void delete(Context context, Survey survey) {
        DocumentFile file = find(context, survey);
        if (file != null) {
            file.delete();
        }
    }

    private static Bitmap scaledAndTurned(ContentResolver resolver, Uri source) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(source)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LARGEST_SIDE) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream in = resolver.openInputStream(source)) {
            decoded = BitmapFactory.decodeStream(in, null, options);
        }
        if (decoded == null) {
            return null;
        }

        int degrees = rotationOf(resolver, source);
        if (degrees == 0) {
            return decoded;
        }
        Matrix turn = new Matrix();
        turn.postRotate(degrees);
        return Bitmap.createBitmap(
                decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), turn, true);
    }

    private static int rotationOf(ContentResolver resolver, Uri source) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return 0;
        }
        try (InputStream in = resolver.openInputStream(source)) {
            if (in == null) {
                return 0;
            }
            int orientation =
                    new ExifInterface(in)
                            .getAttributeInt(
                                    ExifInterface.TAG_ORIENTATION,
                                    ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException exception) {
            return 0;
        }
    }
}
