// JoglCube: JOGL on RISC OS, a spinning cube in a Swing window (GLJPanel: JOGL draws off-screen
// through riscos-mesa's EGL, where RISC3D picks the GPU or software, and copies each frame in).
// Prints the GL vendor, renderer and version, and frames per second; quits after N seconds.
import com.jogamp.opengl.*;
import com.jogamp.opengl.awt.GLCanvas;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.util.FPSAnimator;
import javax.swing.*;

public class JoglCube implements GLEventListener {
    private float angle;
    private int frames;
    private long start;

    public static void main(String[] a) throws Exception {
        int secs = a.length > 0 ? Integer.parseInt(a[0]) : 60;
        System.out.println("JOGL on " + System.getProperty("os.name"));
        GLProfile.initSingleton();
        System.out.println("default device: " + GLProfile.getDefaultDevice());
        GLProfile p = GLProfile.getMaxFixedFunc(true);
        System.out.println("profile: " + p);
        GLCapabilities caps = new GLCapabilities(p);
        // third argument "canvas": a heavyweight GLCanvas, drawn straight
        // into the window (RISC OS: an EGL surface in the work area);
        // otherwise a GLJPanel (offscreen, copied into Swing)
        boolean canvas = a.length > 2 && a[2].equals("canvas");
        System.out.println(canvas ? "GLCanvas" : "GLJPanel");
        java.awt.Component panel = canvas ? new GLCanvas(caps) : new GLJPanel(caps);
        ((GLAutoDrawable) panel).addGLEventListener(new JoglCube());
        panel.setPreferredSize(new java.awt.Dimension(320, 240));
        int fps = a.length > 1 ? Integer.parseInt(a[1]) : 60;
        FPSAnimator anim = new FPSAnimator((GLAutoDrawable) panel, fps, true);
        final JFrame[] frame = new JFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            JFrame f = new JFrame("JOGL cube");
            frame[0] = f;
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(panel);
            f.pack();
            f.setLocation(600, 250);
            f.setVisible(true);
        });
        anim.start();
        Thread.sleep(secs * 1000L);
        System.out.println("timed out");
        // Release the GL context while everything is still loaded
        anim.stop();
        SwingUtilities.invokeAndWait(() -> frame[0].dispose());
        System.out.println("disposed");
        Object hook = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("riscos.glview");
        if (hook instanceof java.util.function.Function) {
            @SuppressWarnings("unchecked")
            int[] st = (int[]) ((java.util.function.Function<Object[], Object>) hook).apply(new Object[] { "stats" });
            System.out.println("polls " + st[0] + ", without waiting " + st[1] + ", flushes " + st[2] + ", GL frames " + st[3]);
        }
        System.exit(0);
    }

    @Override public void init(GLAutoDrawable d) {
        GL gl = d.getGL();
        System.out.println("GL_VENDOR   " + gl.glGetString(GL.GL_VENDOR));
        System.out.println("GL_RENDERER " + gl.glGetString(GL.GL_RENDERER));
        System.out.println("GL_VERSION  " + gl.glGetString(GL.GL_VERSION));
        System.out.println("context: " + d.getContext());
        gl.glEnable(GL.GL_DEPTH_TEST);
        start = System.currentTimeMillis();
    }

    @Override public void display(GLAutoDrawable d) {
        GL2 gl = d.getGL().getGL2();
        gl.glClearColor(0.1f, 0.1f, 0.2f, 1f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
        gl.glMatrixMode(GL2.GL_PROJECTION);
        gl.glLoadIdentity();
        gl.glFrustum(-1, 1, -0.75, 0.75, 2, 10);
        gl.glMatrixMode(GL2.GL_MODELVIEW);
        gl.glLoadIdentity();
        gl.glTranslatef(0, 0, -5);
        gl.glRotatef(angle, 1, 1, 0);
        float[][] c = { {1,0,0}, {0,1,0}, {0,0,1}, {1,1,0}, {1,0,1}, {0,1,1} };
        int[][] faces = { {0,1,2,3}, {4,5,6,7}, {0,1,5,4}, {2,3,7,6}, {0,3,7,4}, {1,2,6,5} };
        float[][] v = { {-1,-1,-1}, {1,-1,-1}, {1,1,-1}, {-1,1,-1}, {-1,-1,1}, {1,-1,1}, {1,1,1}, {-1,1,1} };
        gl.glBegin(GL2.GL_QUADS);
        for (int i = 0; i < 6; i++) {
            gl.glColor3fv(c[i], 0);
            for (int k : faces[i]) gl.glVertex3fv(v[k], 0);
        }
        gl.glEnd();
        angle += 2;
        if (++frames % 60 == 0) {
            System.out.printf("%d frames, %.1f fps%n", frames, frames * 1000.0 / (System.currentTimeMillis() - start));
        }
    }

    @Override public void reshape(GLAutoDrawable d, int x, int y, int w, int h) {
        d.getGL().glViewport(0, 0, w, h);
        System.out.println("reshape " + w + "x" + h);
    }

    @Override public void dispose(GLAutoDrawable d) {}
}
