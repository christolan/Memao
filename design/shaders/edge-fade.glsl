#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#endif

/** @resolution */
uniform vec2 u_resolution;

/** @label Content */
uniform sampler2D u_content;

/**
 * @label Top Control Zone
 * @default 92
 */
uniform float u_top;

/**
 * @label Bottom Control Zone
 * @default 853
 */
uniform float u_bottom;

/**
 * @label Transition Band
 * @default 36
 */
uniform float u_band;

/**
 * @label Control Zone Opacity
 * @default 0.3
 * @range 0, 0.3
 */
uniform float u_rest;

float ease(float t) {
  t = clamp(t, 0.0, 1.0);
  return t * t * (3.0 - 2.0 * t);
}

void main() {
  float y = u_resolution.y - gl_FragCoord.y;
  float edge = u_top * 0.4;
  float foot = (u_resolution.y - u_bottom) * 0.6;
  float a;
  if (y < u_top) {
    a = u_rest * ease((y - edge) / (u_top - edge));
  } else if (y < u_top + u_band) {
    a = u_rest + (1.0 - u_rest) * ease((y - u_top) / u_band);
  } else if (y < u_bottom - u_band) {
    a = 1.0;
  } else if (y < u_bottom) {
    a = u_rest + (1.0 - u_rest) * ease((u_bottom - y) / u_band);
  } else {
    a = u_rest * ease((u_bottom + foot - y) / foot);
  }
  vec4 c = texture2D(u_content, gl_FragCoord.xy / u_resolution);
  gl_FragColor = vec4(c.rgb * a, c.a * a);
}
