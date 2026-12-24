package ddstweak.feature.printerqcamute;

/** One-shot sound evidence for an already confirmed automatic container. */
public final class PrinterQcaSoundPolicy {
    private static final long WINDOW_NANOS=2_000_000_000L;
    public static boolean supportsGameVersion(String version) {
        return "1.21.11".equals(version) || "26.1.2".equals(version)
                || "26.2".equals(version) || "26.3".equals(version);
    }

    /** Printer-owned, unmapped field. Unknown forks fail open without a hard Mixin shadow. */
    public static boolean isClickMode(Object session) {
        if (session==null) return false;
        try {
            java.lang.reflect.Field field=session.getClass().getDeclaredField("clickMode");
            if (field.getType()!=boolean.class || java.lang.reflect.Modifier.isStatic(field.getModifiers())) return false;
            field.setAccessible(true);
            return field.getBoolean(session);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private Object ownedMenu;
    private Cue opening, closing;

    public void opened(Object menu, double x, double y, double z, long now) {
        reset();
        ownedMenu=menu;
        opening=new Cue(x,y,z,now);
    }

    public void closing(Object menu, boolean hidden, double x, double y, double z, long now) {
        if (ownedMenu==null || ownedMenu!=menu) return;
        if (!hidden) { reset(); return; }
        ownedMenu=null;
        closing=new Cue(x,y,z,now);
    }

    public boolean consume(boolean open, double x, double y, double z, long now) {
        Cue cue=open?opening:closing;
        if (cue==null) return false;
        long age=now-cue.time;
        if (age<0 || age>WINDOW_NANOS) {
            clear(open);
            return false;
        }
        double dx=x-cue.x,dy=y-cue.y,dz=z-cue.z;
        if (dx*dx+dy*dy+dz*dz>1.0) return false;
        clear(open);
        return true;
    }

    private void clear(boolean open) {
        if (open) opening=null;
        else closing=null;
    }

    public void reset() {
        ownedMenu=null;
        opening=null;
        closing=null;
    }

    private static final class Cue {
        final double x,y,z;
        final long time;
        Cue(double x,double y,double z,long time) {
            this.x=x; this.y=y; this.z=z; this.time=time;
        }
    }
}
