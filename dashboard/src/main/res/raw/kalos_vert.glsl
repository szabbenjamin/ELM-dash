attribute vec3 vertex;
attribute vec3 normal;
attribute float material;
uniform mat4 projection;
uniform mat4 view;
uniform vec2 size;
varying vec3 eye;
varying vec3 n;
varying vec3 p;
varying float id;
void main() {
    vec4 pos = view * vec4(vertex,1.0);
    eye = -pos.xyz;
    n = mat3(view) * normal;
    id = material;
    p = vertex;
    if (material > 16.5) {
        // Diameters in car space keep the halos in proportion on both Fold screens.
        float diameter = material < 17.5 ? .87 : material < 18.5 ? .56 : material < 19.5 ? .46 : .25;
        gl_PointSize = diameter * projection[0][0] * size.x * .5 / -pos.z;
        pos.z += .065;
    }
    gl_Position = projection * pos;
}
