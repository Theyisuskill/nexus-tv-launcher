package dev.nexus.tvhome;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Live background: an endless neon floor running towards a holographic eclipse ring, with ridges,
 * stars and a horizon glow. The world takes the focused app's colour (accent) and flashes on events.
 * Rendered into a small fixed-size surface (the compositor scales it) to stay cheap on a Mali-G31.
 */
final class NeonRenderer implements GLSurfaceView.Renderer {

    private static final String VERT =
            "attribute vec2 aPos;\n" +
            "varying vec2 vUv;\n" +
            "void main(){ vUv = aPos*0.5+0.5; gl_Position = vec4(aPos,0.0,1.0); }\n";

    private static final String FRAG =
            "precision mediump float;\n" +
            "uniform vec2 uRes; uniform float uTime; uniform vec3 uA; uniform vec3 uB; uniform float uPulse;\n" +
            "varying vec2 vUv;\n" +
            "float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1,311.7)))*43758.5453); }\n" +
            "float ridge(float x){\n" +
            "  float h = sin(x*2.7+1.3)*0.50 + sin(x*6.1+0.4)*0.27 + sin(x*13.3+2.1)*0.12 + sin(x*27.0)*0.05;\n" +
            "  float side = smoothstep(0.18, 0.95, abs(x));\n" +
            "  return (0.012 + 0.085*side) * (0.65 + 0.35*h);\n" +
            "}\n" +
            "void main(){\n" +
            "  float aspect = uRes.x/uRes.y;\n" +
            "  vec2 uv = vUv;\n" +
            "  vec2 p = vec2((uv.x-0.5)*aspect, uv.y);\n" +
            "  float hz = 0.40;\n" +
            "  vec3 accent = uA; vec3 accent2 = uB;\n" +
            "  vec3 col;\n" +
            "  vec2 rc = vec2(0.0, hz + 0.12);\n" +
            "  float R = 0.27;\n" +
            "  if (uv.y >= hz) {\n" +
            "    float sy = (uv.y-hz)/(1.0-hz);\n" +
            "    col = mix(mix(accent2, accent, 0.45)*0.42, vec3(0.008,0.010,0.025), pow(sy, 0.45));\n" +
            "    vec2 g = floor(uv*vec2(360.0,203.0));\n" +
            "    float h = hash(g);\n" +
            "    float tw = 0.55+0.45*sin(uTime*1.7 + h*50.0);\n" +
            "    col += step(0.9962, h) * tw * 0.85 * smoothstep(hz+0.12, 0.95, uv.y);\n" +
            "    vec2 q = p - rc; float r = length(q);\n" +
            "    float inside = 1.0 - smoothstep(R-0.004, R+0.004, r);\n" +
            "    col = mix(col, vec3(0.006,0.007,0.016) + accent*0.05, inside*0.92);\n" +
            "    float ringw = 1.0 + uPulse*1.5;\n" +
            "    col += accent * (exp(-abs(r-R)*190.0/ringw)*1.25 + exp(-abs(r-R)*16.0)*0.32*ringw);\n" +
            "    float a = atan(q.y, q.x);\n" +
            "    float seg1 = step(0.55, fract(a/6.2832*10.0 + uTime*0.035));\n" +
            "    float seg2 = step(0.80, fract(-a/6.2832*24.0 + uTime*0.06));\n" +
            "    col += accent2 * seg1 * exp(-abs(r-R*1.13)*260.0) * 0.85;\n" +
            "    col += accent  * seg2 * exp(-abs(r-R*1.24)*320.0) * 0.55;\n" +
            "    float tick = step(0.93, fract(a/6.2832*72.0)) * step(R*1.30, r) * step(r, R*1.34);\n" +
            "    col += accent * tick * 0.35;\n" +
            "    float m = ridge(p.x);\n" +
            "    float above = uv.y - hz;\n" +
            "    float mtn = 1.0 - smoothstep(m-0.002, m+0.002, above);\n" +
            "    vec3 mcol = vec3(0.012,0.012,0.03) + accent2*0.05;\n" +
            "    col = mix(col, mcol, mtn);\n" +
            "    col += accent2 * exp(-abs(above-m)*420.0) * 0.55 * smoothstep(0.15,0.6,abs(p.x));\n" +
            "  } else {\n" +
            "    float d = hz - uv.y;\n" +
            "    float z = 0.30 / (d + 0.004);\n" +
            "    vec2 g = vec2(p.x * z * 1.15, z + uTime*0.9);\n" +
            "    vec2 gf = abs(fract(g) - 0.5);\n" +
            "    float k = 34.0 / (1.0 + z*0.25);\n" +
            "    float near = smoothstep(0.0, 0.09, d);\n" +
            "    float grid = exp(-gf.x*k*3.0) * smoothstep(0.0, 0.03, d) + exp(-gf.y*k*1.6) * near * near;\n" +
            "    float fade = exp(-z*0.07);\n" +
            "    col = vec3(0.006,0.006,0.018) + mix(accent2, accent, 0.6) * grid * fade * (0.9 + uPulse*0.8);\n" +
            "    vec2 mq = vec2(p.x, hz + (hz - uv.y)*1.6) - rc;\n" +
            "    float mr = length(mq);\n" +
            "    col += accent * exp(-abs(mr-R)*40.0) * 0.25 * smoothstep(0.0, 0.25, d) * (1.0 - smoothstep(0.1, 0.4, d));\n" +
            "  }\n" +
            "  col += accent * exp(-abs(uv.y-hz)*55.0) * 0.55;\n" +
            "  col += accent2 * exp(-abs(uv.y-hz)*9.0) * 0.18;\n" +
            "  vec2 vq = uv - 0.5;\n" +
            "  col *= 1.0 - dot(vq, vq)*0.9;\n" +

            "  gl_FragColor = vec4(col, 1.0);\n" +
            "}\n";

    private int program, aPos, uRes, uTime, uA, uB, uPulse;
    private FloatBuffer quad;
    private int width = 1, height = 1;
    private final long start = SystemClock.uptimeMillis();

    // Colours: current (eased) and target, set from the UI thread.
    private final float[] curA = {0.13f, 0.88f, 1.0f}, curB = {0.55f, 0.36f, 1.0f};
    private volatile float tA0 = 0.13f, tA1 = 0.88f, tA2 = 1.0f;
    private volatile float tB0 = 0.55f, tB1 = 0.36f, tB2 = 1.0f;
    private volatile float pulse = 0f;

    // Telemetry for the HUD.
    volatile String glRenderer = "";
    volatile float fps = 0f, frameMs = 0f;
    private long fpsWindowStart = 0; private int fpsFrames = 0; private float frameAccum = 0f;

    void setAccent(int color) {
        tA0 = ((color >> 16) & 0xff) / 255f; tA1 = ((color >> 8) & 0xff) / 255f; tA2 = (color & 0xff) / 255f;
    }

    void setSecondary(int color) {
        tB0 = ((color >> 16) & 0xff) / 255f; tB1 = ((color >> 8) & 0xff) / 255f; tB2 = (color & 0xff) / 255f;
    }

    void pulse(float amount) { pulse = Math.max(pulse, amount); }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        glRenderer = GLES20.glGetString(GLES20.GL_RENDERER);
        int vs = compile(GLES20.GL_VERTEX_SHADER, VERT);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAG);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        aPos = GLES20.glGetAttribLocation(program, "aPos");
        uRes = GLES20.glGetUniformLocation(program, "uRes");
        uTime = GLES20.glGetUniformLocation(program, "uTime");
        uA = GLES20.glGetUniformLocation(program, "uA");
        uB = GLES20.glGetUniformLocation(program, "uB");
        uPulse = GLES20.glGetUniformLocation(program, "uPulse");
        float[] v = {-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};
        quad = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        quad.put(v).position(0);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = w; height = h;
        GLES20.glViewport(0, 0, w, h);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long t0 = SystemClock.uptimeMillis();
        float e = 0.07f;
        curA[0] += (tA0 - curA[0]) * e; curA[1] += (tA1 - curA[1]) * e; curA[2] += (tA2 - curA[2]) * e;
        curB[0] += (tB0 - curB[0]) * e; curB[1] += (tB1 - curB[1]) * e; curB[2] += (tB2 - curB[2]) * e;
        pulse *= 0.92f;

        GLES20.glUseProgram(program);
        GLES20.glUniform2f(uRes, width, height);
        GLES20.glUniform1f(uTime, ((t0 - start) % 3_600_000L) / 1000f);
        GLES20.glUniform3f(uA, curA[0], curA[1], curA[2]);
        GLES20.glUniform3f(uB, curB[0], curB[1], curB[2]);
        GLES20.glUniform1f(uPulse, pulse);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glFinish();

        long t1 = SystemClock.uptimeMillis();
        frameAccum += (t1 - t0);
        fpsFrames++;
        if (fpsWindowStart == 0) fpsWindowStart = t1;
        long span = t1 - fpsWindowStart;
        if (span >= 1000) {
            fps = fpsFrames * 1000f / span;
            frameMs = frameAccum / fpsFrames;
            fpsFrames = 0; frameAccum = 0; fpsWindowStart = t1;
        }
    }

    private static int compile(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            android.util.Log.e("NEXUS", "shader: " + GLES20.glGetShaderInfoLog(s));
        }
        return s;
    }
}
