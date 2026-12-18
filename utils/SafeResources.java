package td.teladoum.baobab.utils;

import android.content.res.Resources;

/**
 * SafeResources wrapper to catch resource type mismatch exceptions (such as NotFoundException
 * when Chromium's DeviceFormFactor.isTablet() calls getInteger() on non-integer resource IDs).
 */
public class SafeResources extends Resources {
    private final Resources mBase;

    public SafeResources(Resources base) {
        super(base.getAssets(), base.getDisplayMetrics(), base.getConfiguration());
        this.mBase = base;
    }

    @Override
    public int getInteger(int id) throws NotFoundException {
        try {
            return mBase.getInteger(id);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public boolean getBoolean(int id) throws NotFoundException {
        try {
            return mBase.getBoolean(id);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public int[] getIntArray(int id) throws NotFoundException {
        try {
            return mBase.getIntArray(id);
        } catch (Exception e) {
            return new int[0];
        }
    }

    @Override
    public float getDimension(int id) throws NotFoundException {
        try {
            return mBase.getDimension(id);
        } catch (Exception e) {
            return 0f;
        }
    }

    @Override
    public int getDimensionPixelOffset(int id) throws NotFoundException {
        try {
            return mBase.getDimensionPixelOffset(id);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int getDimensionPixelSize(int id) throws NotFoundException {
        try {
            return mBase.getDimensionPixelSize(id);
        } catch (Exception e) {
            return 0;
        }
    }
}
