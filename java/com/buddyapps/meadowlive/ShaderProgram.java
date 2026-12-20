package com.buddyapps.meadowlive;

import android.opengl.GLES20;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;

public final class ShaderProgram {
    private static final String TAG = "MeadowShader";
    public final int programId;
    private final Map<String, Integer> uniformCache = new HashMap<>();
    private final Map<String, Integer> attribCache = new HashMap<>();

    public ShaderProgram(String vertSrc, String fragSrc) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, vertSrc);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragSrc);
        int prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, vs);
        GLES20.glAttachShader(prog, fs);
        GLES20.glLinkProgram(prog);

        int[] linkStatus = new int[1];
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0);
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link error: " + GLES20.glGetProgramInfoLog(prog));
            GLES20.glDeleteProgram(prog);
            prog = 0;
        }
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        this.programId = prog;
    }

    private static int compile(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        int[] compiled = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0);
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile error (" + type + "): " + GLES20.glGetShaderInfoLog(shader));
            GLES20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    public void use() {
        GLES20.glUseProgram(programId);
    }

    public int uniform(String name) {
        Integer loc = uniformCache.get(name);
        if (loc == null) {
            loc = GLES20.glGetUniformLocation(programId, name);
            uniformCache.put(name, loc);
        }
        return loc;
    }

    public int attrib(String name) {
        Integer loc = attribCache.get(name);
        if (loc == null) {
            loc = GLES20.glGetAttribLocation(programId, name);
            attribCache.put(name, loc);
        }
        return loc;
    }

    public void set1i(String name, int v) {
        int loc = uniform(name);
        if (loc >= 0) GLES20.glUniform1i(loc, v);
    }

    public void set1f(String name, float v) {
        int loc = uniform(name);
        if (loc >= 0) GLES20.glUniform1f(loc, v);
    }

    public void set2f(String name, float x, float y) {
        int loc = uniform(name);
        if (loc >= 0) GLES20.glUniform2f(loc, x, y);
    }

    public void set3f(String name, float x, float y, float z) {
        int loc = uniform(name);
        if (loc >= 0) GLES20.glUniform3f(loc, x, y, z);
    }

    public void release() {
        if (programId != 0) {
            GLES20.glDeleteProgram(programId);
        }
    }
}
