package com.buddyapps.meadowlive;

public final class Shaders {
    private Shaders() {}

    public static final String QUAD_VERT =
            "attribute vec2 aPos;\n" +
            "varying vec2 vUv;\n" +
            "void main() {\n" +
            "    vUv = aPos * 0.5 + 0.5;\n" +
            "    gl_Position = vec4(aPos, 0.0, 1.0);\n" +
            "}\n";

    private static final String NOISE_HELPERS =
            "float hash21(vec2 p) {\n" +
            "    p = fract(p * vec2(127.1, 311.7));\n" +
            "    p += dot(p, p + 34.23);\n" +
            "    return fract(p.x * p.y);\n" +
            "}\n" +
            "float valueNoise(vec2 p) {\n" +
            "    vec2 i = floor(p);\n" +
            "    vec2 f = fract(p);\n" +
            "    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);\n" +
            "    float a = hash21(i);\n" +
            "    float b = hash21(i + vec2(1.0, 0.0));\n" +
            "    float c = hash21(i + vec2(0.0, 1.0));\n" +
            "    float d = hash21(i + vec2(1.0, 1.0));\n" +
            "    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);\n" +
            "}\n" +
            "float fbm2D(vec2 p) {\n" +
            "    float v = 0.0;\n" +
            "    float a = 0.5;\n" +
            "    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        v += a * valueNoise(p);\n" +
            "        p = rot * p * 2.04 + vec2(17.1, 31.7);\n" +
            "        a *= 0.5;\n" +
            "    }\n" +
            "    return v;\n" +
            "}\n";

    public static final String SKY_FRAG =
            "precision highp float;\n" +
            "varying vec2 vUv;\n" +
            "uniform sampler2D uMoonTex;\n" +
            "uniform float uAspect;\n" +
            "uniform float uHorizonY;\n" +
            "uniform float uSunElev;\n" +
            "uniform vec2 uSunPos;\n" +
            "uniform vec2 uMoonPos;\n" +
            "uniform float uMoonElev;\n" +
            "uniform float uMoonPhase;\n" +
            "uniform float uMoonIllum;\n" +
            "uniform float uStarAngle;\n" +
            "uniform float uTwinklePhase;\n" +
            "uniform float uCloudCover;\n" +
            "uniform float uRain;\n" +
            "uniform float uFog;\n" +
            "uniform float uFrost;\n" +
            "uniform float uSnow;\n" +
            "uniform float uThunder;\n" +
            NOISE_HELPERS +
            "vec3 starLayer(vec2 p, float scale, float density, float tw) {\n" +
            "    vec2 g = p * scale;\n" +
            "    vec2 id = floor(g);\n" +
            "    vec2 gv = fract(g) - 0.5;\n" +
            "    float h = hash21(id);\n" +
            "    if (h < density) return vec3(0.0);\n" +
            "    vec2 offs = (vec2(hash21(id + 13.7), hash21(id + 71.3)) - 0.5) * 0.74;\n" +
            "    float d = length(gv - offs);\n" +
            "    float mag = (h - density) / (1.0 - density);\n" +
            "    float sz = mix(0.008, 0.024, mag * mag);\n" +
            "    float core = smoothstep(sz, 0.0, d);\n" +
            "    float glint = exp(-d * 65.0) * mag * mag * mag * 0.25;\n" +
            "    float twinkle = 0.78 + 0.22 * sin(tw + h * 53.0);\n" +
            "    float tintSeed = hash21(id + 99.1);\n" +
            "    vec3 tint = mix(vec3(0.84, 0.91, 1.0), vec3(1.0, 0.95, 0.87), tintSeed);\n" +
            "    return tint * (core * core * 1.15 + glint) * twinkle;\n" +
            "}\n" +
            "float segDist(vec2 p, vec2 a, vec2 b) {\n" +
            "    vec2 pa = p - a, ba = b - a;\n" +
            "    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);\n" +
            "    return length(pa - ba * h);\n" +
            "}\n" +
            "float starDot(vec2 p, vec2 s, float r) {\n" +
            "    float d = length(p - s);\n" +
            "    return smoothstep(r, r * 0.15, d) * 1.15 + exp(-d * 1100.0) * 0.18;\n" +
            "}\n" +
            "vec2 constellation(vec2 p) {\n" +
            "    vec2 s0 = vec2(-0.19, 0.16);\n" +
            "    vec2 s1 = vec2(-0.11, 0.22);\n" +
            "    vec2 s2 = vec2(-0.04, 0.17);\n" +
            "    vec2 s3 = vec2(0.05, 0.24);\n" +
            "    vec2 s4 = vec2(0.13, 0.18);\n" +
            "    float line = 0.0;\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, s0, s1)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, s1, s2)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, s2, s3)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, s3, s4)));\n" +
            "    float stars = starDot(p, s0, 0.0016) + starDot(p, s1, 0.0019)\n" +
            "                + starDot(p, s2, 0.0015) + starDot(p, s3, 0.0020) + starDot(p, s4, 0.0016);\n" +
            "\n" +
            "    vec2 b0 = vec2(0.09, -0.02);\n" +
            "    vec2 b1 = vec2(0.18, -0.05);\n" +
            "    vec2 b2 = vec2(0.20, -0.14);\n" +
            "    vec2 b3 = vec2(0.11, -0.13);\n" +
            "    vec2 b4 = vec2(0.03, 0.03);\n" +
            "    vec2 b5 = vec2(-0.03, 0.06);\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b0, b1)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b1, b2)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b2, b3)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b3, b0)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b0, b4)));\n" +
            "    line = max(line, smoothstep(0.0009, 0.0001, segDist(p, b4, b5)));\n" +
            "    stars += starDot(p, b0, 0.0017) + starDot(p, b1, 0.0016) + starDot(p, b2, 0.0018)\n" +
            "           + starDot(p, b3, 0.0016) + starDot(p, b4, 0.0017) + starDot(p, b5, 0.0019);\n" +
            "    return vec2(line * 0.012, stars * 0.72);\n" +
            "}\n" +
            "void main() {\n" +
            "    float skyT = clamp((vUv.y - uHorizonY) / (1.0 - uHorizonY), 0.0, 1.0);\n" +
            "    float daylight = smoothstep(-0.16, 0.28, uSunElev);\n" +
            "    float golden = exp(-pow((uSunElev - 0.025) / 0.14, 2.0));\n" +
            "    float night = smoothstep(0.06, -0.18, uSunElev);\n" +
            "\n" +
            "    vec3 nightTop = vec3(0.016, 0.048, 0.13);\n" +
            "    vec3 nightMid = vec3(0.042, 0.125, 0.28);\n" +
            "    vec3 nightHor = vec3(0.135, 0.285, 0.48);\n" +
            "    vec3 colNight = mix(nightHor, mix(nightMid, nightTop, smoothstep(0.24, 0.95, skyT)), smoothstep(0.0, 0.50, skyT));\n" +
            "\n" +
            "    vec3 dayTop = vec3(0.14, 0.42, 0.78);\n" +
            "    vec3 dayMid = vec3(0.35, 0.62, 0.89);\n" +
            "    vec3 dayHor = vec3(0.71, 0.85, 0.95);\n" +
            "    vec3 colDay = mix(dayHor, mix(dayMid, dayTop, smoothstep(0.28, 0.95, skyT)), smoothstep(0.0, 0.46, skyT));\n" +
            "\n" +
            "    vec3 skyCol = mix(colNight, colDay, daylight);\n" +
            "\n" +
            "    vec3 goldTop = vec3(0.26, 0.34, 0.54);\n" +
            "    vec3 goldMid = vec3(0.62, 0.47, 0.48);\n" +
            "    vec3 goldHor = vec3(0.97, 0.64, 0.35);\n" +
            "    vec3 colGold = mix(goldHor, mix(goldMid, goldTop, smoothstep(0.28, 0.92, skyT)), smoothstep(0.0, 0.42, skyT));\n" +
            "    skyCol = mix(skyCol, colGold, golden * 0.76);\n" +
            "\n" +
            "    float nightScale = mix(1.0, 0.24, night);\n" +
            "    vec3 rainSky  = mix(vec3(0.42, 0.48, 0.53), vec3(0.16, 0.21, 0.27), pow(skyT, 0.65)) * nightScale;\n" +
            "    vec3 fogSky   = mix(vec3(0.87, 0.89, 0.90), vec3(0.69, 0.73, 0.77), pow(skyT, 0.72)) * nightScale;\n" +
            "    vec3 frostSky = mix(vec3(0.89, 0.92, 0.95), vec3(0.43, 0.61, 0.78), pow(skyT, 0.58)) * mix(1.0, 0.32, night);\n" +
            "    vec3 snowSky  = mix(vec3(0.82, 0.85, 0.89), vec3(0.55, 0.65, 0.76), pow(skyT, 0.64)) * mix(1.0, 0.32, night);\n" +
            "\n" +
            "    skyCol = mix(skyCol, mix(skyCol, vec3(dot(skyCol, vec3(0.33))) * 0.96 + vec3(0.02, 0.04, 0.07), 0.40), clamp(uCloudCover, 0.0, 1.0) * 0.55);\n" +
            "    skyCol = mix(skyCol, frostSky, uFrost * 0.86);\n" +
            "    skyCol = mix(skyCol, snowSky, uSnow * 0.88);\n" +
            "    skyCol = mix(skyCol, rainSky, uRain * 0.90);\n" +
            "    skyCol = mix(skyCol, fogSky, uFog * 0.92);\n" +
            "\n" +
            "    float weatherBlock = clamp(max(uCloudCover * 0.58, max(uRain, max(uFog, uSnow))), 0.0, 1.0);\n" +
            "    float starVis = night * (1.0 - 0.90 * weatherBlock) * smoothstep(0.0, 0.22, skyT);\n" +
            "    if (starVis > 0.01) {\n" +
            "        vec2 center = vec2(0.5, 0.68);\n" +
            "        vec2 rel = vec2((vUv.x - center.x) * uAspect, vUv.y - center.y);\n" +
            "        float ca = cos(uStarAngle), sa = sin(uStarAngle);\n" +
            "        vec2 rotP = vec2(rel.x * ca - rel.y * sa, rel.x * sa + rel.y * ca);\n" +
            "\n" +
            "        float mwBand = exp(-pow((rotP.x * 0.88 + rotP.y * 0.46) * 4.8, 2.0));\n" +
            "        float mwDetail = fbm2D(rotP * 7.5 + 3.1);\n" +
            "        skyCol += vec3(0.06, 0.11, 0.20) * mwBand * smoothstep(0.32, 0.78, mwDetail) * starVis;\n" +
            "\n" +
            "        vec3 s1 = starLayer(rotP, 18.0, 0.920, uTwinklePhase);\n" +
            "        vec3 s2 = starLayer(rotP + 1.37, 38.0, 0.925, uTwinklePhase * 1.25);\n" +
            "        vec3 s3 = starLayer(rotP + 4.91, 78.0, 0.935, uTwinklePhase * 0.9);\n" +
            "        vec2 cRes = constellation(rotP);\n" +
            "        skyCol += (s1 * 1.0 + s2 * 0.65 + s3 * 0.40) * starVis;\n" +
            "        skyCol += vec3(0.65, 0.78, 0.96) * cRes.x * starVis + vec3(0.92, 0.96, 1.0) * cRes.y * starVis;\n" +
            "    }\n" +
            "\n" +
            "    // Sun\n" +
            "    float sunVis = smoothstep(-0.10, 0.04, uSunElev) * (1.0 - 0.88 * uRain) * (1.0 - 0.76 * uFog) * (1.0 - 0.82 * uSnow);\n" +
            "    if (sunVis > 0.005) {\n" +
            "        vec2 sd = vec2((vUv.x - uSunPos.x) * uAspect, vUv.y - uSunPos.y);\n" +
            "        float dist = length(sd);\n" +
            "        float discR = mix(0.022, 0.026, golden);\n" +
            "        float disc = smoothstep(discR, discR * 0.72, dist);\n" +
            "        float glow = exp(-dist * mix(5.2, 3.8, golden)) * 0.70 + exp(-dist * 18.0) * 0.90;\n" +
            "        float ang = atan(sd.y, sd.x);\n" +
            "        float rays = 0.88 + 0.12 * sin(ang * 12.0 + 0.7) * sin(ang * 5.0);\n" +
            "        vec3 sunColor = mix(vec3(1.0, 0.98, 0.92), vec3(1.0, 0.75, 0.40), golden);\n" +
            "        sunColor = mix(sunColor, vec3(0.96, 0.98, 1.0), uFrost * 0.72);\n" +
            "        skyCol += sunColor * (glow * rays * 0.66 + disc * 1.25) * sunVis * smoothstep(uHorizonY - 0.03, uHorizonY + 0.01, vUv.y);\n" +
            "    }\n" +
            "\n" +
            "    // Photorealistic HD Moon texture + 3D lunar phase shading (matched to 95% PNG disc radius)\n" +
            "    float moonVis = smoothstep(-0.08, 0.08, uMoonElev) * (1.0 - 0.90 * uRain) * (1.0 - 0.85 * uFog) * (1.0 - 0.82 * uSnow) * (1.0 - 0.72 * daylight);\n" +
            "    if (moonVis > 0.005) {\n" +
            "        vec2 md = vec2((vUv.x - uMoonPos.x) * uAspect, vUv.y - uMoonPos.y);\n" +
            "        float mDist = length(md);\n" +
            "        float mRad = 0.029;\n" +
            "        float halo = exp(-mDist * 7.2) * (0.20 + 0.45 * uMoonIllum) + exp(-mDist * 24.0) * 0.28 * uMoonIllum;\n" +
            "        skyCol += vec3(0.48, 0.66, 0.94) * halo * moonVis * smoothstep(uHorizonY - 0.02, uHorizonY + 0.01, vUv.y);\n" +
            "        float boxR = mRad / 0.95;\n" +
            "        if (abs(md.x) < boxR && abs(md.y) < boxR) {\n" +
            "            vec2 texUv = vec2(md.x / (boxR * 2.0) + 0.5, 0.5 - md.y / (boxR * 2.0));\n" +
            "            vec4 mTex = texture2D(uMoonTex, texUv);\n" +
            "            vec2 sphereXY = md / mRad;\n" +
            "            float r2 = dot(sphereXY, sphereXY);\n" +
            "            if (r2 < 1.0 && mTex.a > 0.02) {\n" +
            "                float nz = sqrt(max(0.0, 1.0 - r2));\n" +
            "                vec3 norm = normalize(vec3(sphereXY.x, sphereXY.y, nz));\n" +
            "                float pAng = uMoonPhase * 6.2831853;\n" +
            "                vec3 lightDir = normalize(vec3(sin(pAng), 0.14, -cos(pAng)));\n" +
            "                float lit = smoothstep(-0.04, 0.14, dot(norm, lightDir));\n" +
            "                vec3 darkSide = skyCol * 0.96 + mTex.rgb * 0.04;\n" +
            "                vec3 litSide = mTex.rgb * vec3(1.02, 1.04, 1.08) * 1.10;\n" +
            "                vec3 moonFinal = mix(darkSide, litSide, lit);\n" +
            "                skyCol = mix(skyCol, moonFinal, mTex.a * moonVis);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "\n" +
            "    if (uThunder > 0.01) {\n" +
            "        float flashMask = smoothstep(0.30, 0.85, vUv.y) * (1.0 - smoothstep(0.85, 1.0, vUv.y));\n" +
            "        skyCol += vec3(0.42, 0.50, 0.65) * uThunder * flashMask * 0.55;\n" +
            "    }\n" +
            "\n" +
            "    // Below horizon: transition smoothly into dark meadow earth base (no bright sky bar under grass!)\n" +
            "    vec3 earthDay = vec3(0.11, 0.14, 0.06);\n" +
            "    vec3 earthNight = vec3(0.02, 0.035, 0.045);\n" +
            "    vec3 earthCol = mix(earthNight, earthDay, daylight);\n" +
            "    earthCol = mix(earthCol, vec3(0.68, 0.74, 0.82) * mix(1.0, 0.36, night), uSnow * 0.90);\n" +
            "    earthCol = mix(earthCol, vec3(0.25, 0.32, 0.36) * mix(1.0, 0.38, night), uFrost * 0.75);\n" +
            "    skyCol = mix(earthCol, skyCol, smoothstep(uHorizonY - 0.06, uHorizonY, vUv.y));\n" +
            "\n" +
            "    skyCol += (hash21(vUv * 1200.0) - 0.5) / 255.0;\n" +
            "    gl_FragColor = vec4(skyCol, 1.0);\n" +
            "}\n";

    // Layer 2: Aspect-corrected seamless horizontal HD clouds (no stretching, silky alpha)
    public static final String CLOUD_FRAG =
            "precision highp float;\n" +
            "varying vec2 vUv;\n" +
            "uniform sampler2D uCloudTex;\n" +
            "uniform float uAspect;\n" +
            "uniform float uHorizonY;\n" +
            "uniform float uCloudScroll; // wraps [0, 1.0)\n" +
            "uniform float uCloudCover;\n" +
            "uniform float uSunElev;\n" +
            "uniform vec2 uSunPos;\n" +
            "uniform vec2 uMoonPos;\n" +
            "uniform float uMoonIllum;\n" +
            "uniform float uRain;\n" +
            "uniform float uFog;\n" +
            "uniform float uFrost;\n" +
            "uniform float uSnow;\n" +
            "uniform float uThunder;\n" +
            "void main() {\n" +
            "    if (vUv.y < uHorizonY - 0.01) discard;\n" +
            "    float skyH = 1.0 - uHorizonY;\n" +
            "    float skyT = clamp((vUv.y - uHorizonY) / skyH, 0.0, 1.0);\n" +
            "    float daylight = smoothstep(-0.16, 0.28, uSunElev);\n" +
            "    float golden = exp(-pow((uSunElev - 0.025) / 0.14, 2.0));\n" +
            "    float night = smoothstep(0.06, -0.18, uSunElev);\n" +
            "\n" +
            "    // True 1:1 aspect ratio mapping for 2048x1024 (2.0:1) clouds_tile.png\n" +
            "    // skyAspect = uAspect / skyH; for 2:1 texture, uSpan = skyAspect / 2.0 * vSpan\n" +
            "    float skyAspect = uAspect / skyH;\n" +
            "    float vSpan1 = 1.15;\n" +
            "    float uSpan1 = (skyAspect / 2.0) * vSpan1;\n" +
            "    float tileX1 = vUv.x * uSpan1 + uCloudScroll;\n" +
            "    float tileV1 = clamp(1.0 - skyT * vSpan1, 0.0, 1.0);\n" +
            "    vec4 c1 = texture2D(uCloudTex, vec2(tileX1, tileV1));\n" +
            "\n" +
            "    float vSpan2 = 1.35;\n" +
            "    float uSpan2 = (skyAspect / 2.0) * vSpan2;\n" +
            "    float tileX2 = vUv.x * uSpan2 + uCloudScroll * 2.0 + 0.41;\n" +
            "    float tileV2 = clamp(1.0 - (skyT * vSpan2 - 0.12), 0.0, 1.0);\n" +
            "    vec4 c2 = texture2D(uCloudTex, vec2(tileX2, tileV2));\n" +
            "\n" +
            "    // Silky-smooth non-quantized cloud alpha driven gently by cloud cover\n" +
            "    float baseA = clamp(c1.a * 0.78 + c2.a * 0.35, 0.0, 1.0);\n" +
            "    float coverGain = mix(0.28, 1.05, clamp(uCloudCover * 0.85 + uRain * 0.90 + uFog * 0.80 + uSnow * 0.85, 0.0, 1.0));\n" +
            "    float alpha = clamp(baseA * coverGain, 0.0, 0.94) * smoothstep(0.0, 0.10, skyT) * smoothstep(1.0, 0.88, skyT);\n" +
            "\n" +
            "    float lum = clamp(dot(c1.rgb, vec3(0.33)) * 0.75 + dot(c2.rgb, vec3(0.33)) * 0.25, 0.0, 1.0);\n" +
            "    vec3 dayCol = mix(vec3(0.68, 0.76, 0.86), vec3(0.99, 0.995, 1.0), smoothstep(0.62, 0.96, lum));\n" +
            "    vec3 goldCol = mix(vec3(0.42, 0.28, 0.34), vec3(0.98, 0.68, 0.44), smoothstep(0.60, 0.95, lum));\n" +
            "    vec3 nightCol = mix(vec3(0.06, 0.11, 0.22), vec3(0.26, 0.39, 0.58), smoothstep(0.60, 0.95, lum));\n" +
            "\n" +
            "    vec3 col = mix(nightCol, dayCol, daylight);\n" +
            "    col = mix(col, goldCol, golden * 0.82);\n" +
            "\n" +
            "    // Moonlit & sunlit cloud scattering + gentle transparency right near moon disc\n" +
            "    vec2 md = vec2((vUv.x - uMoonPos.x) * uAspect, vUv.y - uMoonPos.y);\n" +
            "    float mDist = length(md);\n" +
            "    float moonScatter = exp(-mDist * 3.8) * (0.28 + 0.72 * uMoonIllum) * night;\n" +
            "    col += vec3(0.46, 0.64, 0.90) * moonScatter;\n" +
            "    alpha *= mix(0.62, 1.0, smoothstep(0.025, 0.085, mDist));\n" +
            "\n" +
            "    vec2 sd = vec2((vUv.x - uSunPos.x) * uAspect, vUv.y - uSunPos.y);\n" +
            "    float sunScatter = exp(-length(sd) * 3.2) * smoothstep(-0.08, 0.15, uSunElev);\n" +
            "    col += mix(vec3(0.25, 0.25, 0.22), vec3(0.55, 0.32, 0.12), golden) * sunScatter;\n" +
            "\n" +
            "    float nDim = mix(1.0, 0.26, night);\n" +
            "    vec3 stormCol = mix(vec3(0.16, 0.20, 0.25), vec3(0.42, 0.48, 0.54), lum) * nDim;\n" +
            "    vec3 fogCol   = mix(vec3(0.78, 0.81, 0.84), vec3(0.91, 0.92, 0.94), lum) * nDim;\n" +
            "    vec3 snowCol  = mix(vec3(0.64, 0.71, 0.79), vec3(0.86, 0.89, 0.93), lum) * mix(1.0, 0.34, night);\n" +
            "    col = mix(col, stormCol, uRain * 0.92);\n" +
            "    col = mix(col, fogCol, uFog * 0.88);\n" +
            "    col = mix(col, snowCol, uSnow * 0.86);\n" +
            "    col += vec3(0.48, 0.55, 0.68) * uThunder * (0.4 + 0.6 * lum);\n" +
            "\n" +
            "    gl_FragColor = vec4(col, alpha * (1.0 - uFrost * 0.48));\n" +
            "}\n";

    // Layer 3: HD Textured Treeline anchored cleanly behind meadow horizon (zero bottom gap)
    public static final String TREELINE_FRAG =
            "precision highp float;\n" +
            "varying vec2 vUv;\n" +
            "uniform sampler2D uTreeTex;\n" +
            "uniform sampler2D uTreeSnowTex;\n" +
            "uniform float uAspect;\n" +
            "uniform float uHorizonY;\n" +
            "uniform float uMistScroll;\n" +
            "uniform float uSunElev;\n" +
            "uniform float uMoonIllum;\n" +
            "uniform float uRain;\n" +
            "uniform float uFog;\n" +
            "uniform float uFrost;\n" +
            "uniform float uSnow;\n" +
            NOISE_HELPERS +
            "void main() {\n" +
            "    // Anchor tree base at 0.215 (well below meadow grass horizon ~0.245) with true 1.60 aspect\n" +
            "    float treeBot = uHorizonY - 0.045;\n" +
            "    float treeH = clamp(uAspect / 1.60, 0.22, 0.42);\n" +
            "    float treeTop = treeBot + treeH;\n" +
            "    if (vUv.y < treeBot - 0.01 || vUv.y > treeTop + 0.04) discard;\n" +
            "\n" +
            "    float daylight = smoothstep(-0.16, 0.28, uSunElev);\n" +
            "    float golden = exp(-pow((uSunElev - 0.025) / 0.14, 2.0));\n" +
            "    float night = smoothstep(0.06, -0.18, uSunElev);\n" +
            "\n" +
            "    float localY = clamp((vUv.y - treeBot) / treeH, 0.0, 1.0);\n" +
            "    vec2 tUv = vec2(vUv.x, 1.0 - localY);\n" +
            "\n" +
            "    vec4 tNorm = texture2D(uTreeTex, tUv);\n" +
            "    vec4 tSnow = texture2D(uTreeSnowTex, tUv);\n" +
            "    float winterMix = clamp(max(uSnow, uFrost * 0.88), 0.0, 1.0);\n" +
            "    vec3 baseRgb = mix(tNorm.rgb, tSnow.rgb, winterMix);\n" +
            "    float treeAlpha = mix(tNorm.a, tSnow.a, winterMix) * step(treeBot, vUv.y) * step(vUv.y, treeTop);\n" +
            "\n" +
            "    float isDistRight = smoothstep(0.42, 0.54, vUv.x);\n" +
            "    vec3 dayTint = mix(vec3(0.75, 0.82, 0.72), vec3(0.95, 0.98, 0.95), isDistRight * 0.5);\n" +
            "    vec3 nightTint = mix(vec3(0.11, 0.17, 0.25), vec3(0.18, 0.26, 0.38), uMoonIllum * 0.6 + isDistRight * 0.3);\n" +
            "    vec3 lit = mix(nightTint, dayTint, daylight);\n" +
            "    lit = mix(lit, vec3(0.95, 0.65, 0.42) * mix(0.45, 0.85, isDistRight), golden * 0.62);\n" +
            "    lit = mix(lit, lit * vec3(0.72, 0.78, 0.82), uRain * 0.65);\n" +
            "\n" +
            "    vec3 treeCol = baseRgb * lit;\n" +
            "    treeCol = mix(treeCol, treeCol * vec3(0.86, 0.93, 1.04), uFrost * 0.65);\n" +
            "\n" +
            "    vec3 hazeCol = mix(vec3(0.13, 0.25, 0.40), vec3(0.76, 0.83, 0.89), daylight);\n" +
            "    hazeCol = mix(hazeCol, vec3(0.92, 0.70, 0.46), golden * 0.58);\n" +
            "    hazeCol = mix(hazeCol, vec3(0.80, 0.83, 0.86) * mix(1.0, 0.34, night), max(uFog, max(uRain, uSnow)) * 0.82);\n" +
            "    treeCol = mix(treeCol, hazeCol, isDistRight * clamp(0.28 + uFog * 0.62 + uFrost * 0.30, 0.0, 0.92));\n" +
            "\n" +
            "    // Low-lying drifting horizon mist ribbons\n" +
            "    float mistN = fbm2D(vec2(vUv.x * 4.5 * uAspect + uMistScroll * 12.0, (vUv.y - uHorizonY) * 28.0));\n" +
            "    float mistBand = exp(-pow((vUv.y - (uHorizonY + 0.005)) / mix(0.024, 0.085, uFog), 2.0));\n" +
            "    float mistAmt = mistBand * smoothstep(0.28, 0.78, mistN) * clamp(0.22 + night * 0.18 + uFrost * 0.38 + uRain * 0.44 + uFog * 0.80, 0.0, 0.94);\n" +
            "    vec3 mistCol = mix(vec3(0.22, 0.33, 0.46), vec3(0.88, 0.90, 0.92), daylight);\n" +
            "    mistCol = mix(mistCol, vec3(0.94, 0.76, 0.56), golden * 0.50);\n" +
            "\n" +
            "    vec3 outCol = mix(treeCol, mistCol, mistAmt * mix(0.80, 0.35, 1.0 - isDistRight));\n" +
            "    float outAlpha = max(treeAlpha, mistAmt * 0.82);\n" +
            "    gl_FragColor = vec4(outCol, clamp(outAlpha, 0.0, 1.0));\n" +
            "}\n";

    // Layer 4: Aspect-corrected HD Textured Wild Meadow Grass + Wind Sway Shader
    public static final String MEADOW_FRAG =
            "precision highp float;\n" +
            "varying vec2 vUv;\n" +
            "uniform sampler2D uMeadowTex;\n" +
            "uniform sampler2D uMeadowSnowTex;\n" +
            "uniform float uAspect;\n" +
            "uniform float uHorizonY;\n" +
            "uniform float uWindPhase;\n" +
            "uniform float uWindAmp;\n" +
            "uniform float uSunElev;\n" +
            "uniform float uMoonIllum;\n" +
            "uniform float uCloudCover;\n" +
            "uniform float uRain;\n" +
            "uniform float uFog;\n" +
            "uniform float uFrost;\n" +
            "uniform float uSnow;\n" +
            "void main() {\n" +
            "    // Meadow spans bottom 0..0.38 (dense grass up to ~0.24, tall plumes rising above treeline base)\n" +
            "    float mTop = uHorizonY + 0.125;\n" +
            "    if (vUv.y > mTop) discard;\n" +
            "    float localY = clamp(vUv.y / mTop, 0.0, 1.0);\n" +
            "    float daylight = smoothstep(-0.16, 0.28, uSunElev);\n" +
            "    float golden = exp(-pow((uSunElev - 0.025) / 0.14, 2.0));\n" +
            "    float night = smoothstep(0.06, -0.18, uSunElev);\n" +
            "\n" +
            "    // Exact 1:1 aspect ratio for 1440x800 (1.80:1) meadow_grass.png on ANY phone aspect\n" +
            "    float texUSpan = (uAspect / mTop) / 1.80;\n" +
            "\n" +
            "    float wave1 = sin(uWindPhase + vUv.x * 8.0 + localY * 4.5);\n" +
            "    float wave2 = 0.45 * sin(uWindPhase * 2.0 + vUv.x * 17.0 - localY * 3.0);\n" +
            "    float bend = (wave1 + wave2) * uWindAmp * pow(localY, 1.35);\n" +
            "\n" +
            "    // Back depth meadow layer\n" +
            "    float bendBack = (sin(uWindPhase + vUv.x * 6.0 + 1.9) * 0.6) * uWindAmp * pow(localY, 1.3);\n" +
            "    vec2 uvBack = vec2(vUv.x * texUSpan * 1.15 + 0.37 - bendBack * 0.55, 1.0 - clamp(localY * 1.06 - 0.04, 0.0, 1.0));\n" +
            "    vec4 backGrass = texture2D(uMeadowTex, uvBack);\n" +
            "    vec4 backSnow  = texture2D(uMeadowSnowTex, uvBack);\n" +
            "    vec4 backSample = mix(backGrass, backSnow, uSnow);\n" +
            "\n" +
            "    // Front crisp HD wild grass & tall seed plumes\n" +
            "    vec2 uvFront = vec2(vUv.x * texUSpan - bend, 1.0 - localY);\n" +
            "    vec4 frontGrass = texture2D(uMeadowTex, uvFront);\n" +
            "    vec4 frontSnow  = texture2D(uMeadowSnowTex, uvFront);\n" +
            "    vec4 frontSample = mix(frontGrass, frontSnow, uSnow);\n" +
            "\n" +
            "    vec3 baseRgb = mix(backSample.rgb * 0.68, frontSample.rgb, frontSample.a);\n" +
            "    float alpha = clamp(max(frontSample.a, backSample.a * 0.85), 0.0, 1.0);\n" +
            "    if (alpha < 0.01) discard;\n" +
            "\n" +
            "    vec3 dayTint = vec3(1.02, 1.00, 0.94);\n" +
            "    vec3 nightTint = vec3(0.28, 0.42, 0.56) * (0.58 + 0.72 * uMoonIllum * (1.0 - 0.50 * uCloudCover));\n" +
            "    vec3 tint = mix(nightTint, dayTint, daylight);\n" +
            "    tint = mix(tint, vec3(1.18, 0.82, 0.52), golden * 0.65);\n" +
            "    tint = mix(tint, tint * vec3(0.70, 0.76, 0.70), uRain * 0.62);\n" +
            "    tint = mix(tint, tint * vec3(0.86, 0.88, 0.85), uFog * 0.48);\n" +
            "\n" +
            "    vec3 col = baseRgb * tint;\n" +
            "\n" +
            "    // Severe cold crystalline rime frost overlay\n" +
            "    float lum = dot(baseRgb, vec3(0.33));\n" +
            "    vec3 rimeCol = mix(vec3(0.28, 0.35, 0.40), vec3(0.88, 0.93, 0.98), smoothstep(0.18, 0.62, lum) * (0.45 + 0.55 * localY)) * mix(1.0, 0.42, night);\n" +
            "    col = mix(col, rimeCol, uFrost * 0.78);\n" +
            "\n" +
            "    gl_FragColor = vec4(col, alpha);\n" +
            "}\n";

    public static final String PARTICLE_VERT =
            "attribute vec2 aCorner;\n" +
            "attribute vec3 aSeed;\n" +
            "attribute float aSpeed;\n" +
            "varying vec2 vCorner;\n" +
            "varying float vDepth;\n" +
            "uniform float uAspect;\n" +
            "uniform float uScroll;\n" +
            "uniform float uWobble;\n" +
            "uniform float uIsSnow;\n" +
            "void main() {\n" +
            "    vCorner = aCorner;\n" +
            "    vDepth = aSeed.z;\n" +
            "    float y = 1.06 - fract(aSeed.y + uScroll * aSpeed) * 1.14;\n" +
            "    float x = aSeed.x;\n" +
            "    if (uIsSnow > 0.5) {\n" +
            "        x += sin(uWobble + aSeed.y * 12.0 + y * 5.5) * mix(0.015, 0.032, aSeed.z);\n" +
            "        float r = mix(0.0042, 0.012, aSeed.z);\n" +
            "        vec2 off = vec2(aCorner.x * r / max(0.35, uAspect), aCorner.y * r);\n" +
            "        gl_Position = vec4((x + off.x) * 2.0 - 1.0, (y + off.y) * 2.0 - 1.0, 0.0, 1.0);\n" +
            "    } else {\n" +
            "        float tilt = -0.013;\n" +
            "        x = fract(x - fract(aSeed.y + uScroll * aSpeed) * 0.13);\n" +
            "        float len = mix(0.030, 0.058, aSeed.z);\n" +
            "        float wid = mix(0.0010, 0.0016, aSeed.z) / max(0.35, uAspect);\n" +
            "        float px = x + aCorner.x * wid + aCorner.y * tilt * 0.45;\n" +
            "        float py = y + aCorner.y * len;\n" +
            "        gl_Position = vec4(px * 2.0 - 1.0, py * 2.0 - 1.0, 0.0, 1.0);\n" +
            "    }\n" +
            "}\n";

    public static final String PARTICLE_FRAG =
            "precision mediump float;\n" +
            "varying vec2 vCorner;\n" +
            "varying float vDepth;\n" +
            "uniform float uIsSnow;\n" +
            "uniform float uOpacity;\n" +
            "uniform float uNight;\n" +
            "void main() {\n" +
            "    if (uIsSnow > 0.5) {\n" +
            "        float d = length(vCorner);\n" +
            "        float soft = mix(0.45, 0.10, vDepth);\n" +
            "        float a = smoothstep(1.0, soft, d) * mix(0.42, 0.88, vDepth) * uOpacity;\n" +
            "        vec3 c = mix(vec3(0.95, 0.97, 1.0), vec3(0.55, 0.66, 0.80), uNight * 0.72);\n" +
            "        gl_FragColor = vec4(c, a);\n" +
            "    } else {\n" +
            "        float ax = 1.0 - abs(vCorner.x);\n" +
            "        float ay = 1.0 - abs(vCorner.y);\n" +
            "        float a = ax * sqrt(max(0.0, ay)) * mix(0.18, 0.44, vDepth) * uOpacity;\n" +
            "        vec3 c = mix(vec3(0.76, 0.83, 0.89), vec3(0.42, 0.50, 0.60), uNight * 0.70);\n" +
            "        gl_FragColor = vec4(c, a);\n" +
            "    }\n" +
            "}\n";
}
