#version 150
in vec2 uv;
in vec4 col;
uniform float GameTime;
out vec4 fragColor;
void main() {
    // przytnij do zaokraglonego okna 640x390
    vec2 q = abs(uv) - vec2(320.0, 195.0) + 12.0;
    if (length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) > 12.0) discard;
    vec2 p = uv / vec2(640.0, 390.0) + 0.5;
    float t = GameTime * 1200.0;
    float a = 0.0;
    for (int i = 0; i < 3; i++) {
        float f = float(i);
        float y = 0.3 + 0.22 * f + 0.09 * sin(p.x * (4.0 + f) + t * (0.6 + 0.2 * f) + f * 2.0);
        a += exp(-abs(p.y - y) * 11.0);
    }
    fragColor = vec4(col.rgb, clamp(a * 0.22, 0.0, 0.4));
}
