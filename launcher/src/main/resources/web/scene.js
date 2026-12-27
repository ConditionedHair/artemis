const TAU = Math.PI * 2;
const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
const lerp = (a, b, t) => a + (b - a) * t;
const smooth = (a, b, v) => { const t = clamp((v - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
const damp = (a, b, k, dt) => lerp(a, b, 1 - Math.exp(-k * dt));
const wrap = (a) => a - TAU * Math.round(a / TAU);
const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16) / 255);
const hash = (x, y, z = 0) => { const s = Math.sin(x * 127.1 + y * 311.7 + z * 74.7) * 43758.5453; return s - Math.floor(s); };

const I = () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
const T = (x, y, z) => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1];
const S = (x, y = x, z = x) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
const RX = (a) => { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, 0, c, s, 0, 0, -s, c, 0, 0, 0, 0, 1]; };
const RY = (a) => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, 0, 0, 0, 1]; };
const RZ = (a) => { const c = Math.cos(a), s = Math.sin(a); return [c, s, 0, 0, -s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
const mul2 = (a, b) => {
  const o = new Array(16);
  for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3];
  return o;
};
const mul = (...m) => m.reduce(mul2);
const point = (m, p) => [0, 1, 2, 3].map((r) => m[r] * p[0] + m[4 + r] * p[1] + m[8 + r] * p[2] + m[12 + r]);
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const len = (a) => Math.hypot(a[0], a[1], a[2]);
const norm = (a) => { const l = len(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
const mix3 = (a, b, t) => [lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)];
const lookAt = (e, t) => {
  const z = norm(sub(e, t)), x = norm(cross([0, 1, 0], z)), y = cross(z, x);
  const d = (v) => -(v[0] * e[0] + v[1] * e[1] + v[2] * e[2]);
  return [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, d(x), d(y), d(z), 1];
};
const segment = (a, b, w) => {
  const d = sub(b, a), l = len(d), y = norm(d), x = norm(cross(Math.abs(y[1]) > 0.95 ? [1, 0, 0] : [0, 1, 0], y)), z = cross(x, y);
  return [x[0] * w, x[1] * w, x[2] * w, 0, y[0] * l, y[1] * l, y[2] * l, 0, z[0] * w, z[1] * w, z[2] * w, 0, a[0], a[1], a[2], 1];
};

const FACES = [
  { n: [0, 0, 1], o: [0, 0, 1], u: [1, 0, 0], v: [0, 1, 0] },
  { n: [0, 0, -1], o: [1, 0, 0], u: [-1, 0, 0], v: [0, 1, 0] },
  { n: [-1, 0, 0], o: [0, 0, 0], u: [0, 0, 1], v: [0, 1, 0] },
  { n: [1, 0, 0], o: [1, 0, 1], u: [0, 0, -1], v: [0, 1, 0] },
  { n: [0, 1, 0], o: [0, 1, 1], u: [1, 0, 0], v: [0, 0, -1] },
  { n: [0, -1, 0], o: [0, 0, 1], u: [1, 0, 0], v: [0, 0, -1] },
];

function pushBox(out, x, y, z, w, h, d, color, emissive = 0, faces = null, rects = null) {
  FACES.forEach((f, i) => {
    if (faces && !faces[i]) return;
    const s = [w, h, d], at = [x, y, z];
    const corner = (a, b) => [0, 1, 2].map((k) => at[k] + (f.o[k] + f.u[k] * a + f.v[k] * b) * s[k]);
    const su = Math.abs(f.u[0] * w + f.u[1] * h + f.u[2] * d), sv = Math.abs(f.v[0] * w + f.v[1] * h + f.v[2] * d);
    const base = [x * 16 + z * 48 + i * 37, y * 16 + i * 53 + z * 16];
    [[0, 0], [1, 0], [1, 1], [0, 0], [1, 1], [0, 1]].forEach(([a, b]) => {
      const p = corner(a, b);
      const uv = rects ? [rects[i][0] + rects[i][2] * a, rects[i][1] + rects[i][3] * (1 - b)] : [base[0] + su * 16 * a, base[1] + sv * 16 * b];
      out.push(...p, ...f.n, ...uv, ...color, emissive);
    });
  });
}

function skinRects(u, v, w, h, d) {
  const r = (x, y, a, b) => [x / 64, y / 64, a / 64, b / 64];
  return [r(u + d, v + d, w, h), r(u + 2 * d + w, v + d, w, h), r(u, v + d, d, h), r(u + d + w, v + d, d, h), r(u + d, v, w, d), r(u + d + w, v, w, d)];
}

function defaultSkin() {
  const c = document.createElement('canvas');
  c.width = c.height = 64;
  const g = c.getContext('2d');
  const px = (x, y, w, h, color, noise = 0.09) => {
    const base = hex(color);
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
      const k = 1 + (hash(x + i, y + j, 3) - 0.5) * 2 * noise;
      g.fillStyle = `rgb(${base.map((b) => Math.round(clamp(b * k, 0, 1) * 255)).join(',')})`;
      g.fillRect(x + i, y + j, 1, 1);
    }
  };
  const skin = '#f2cfb8', blush = '#e3a996', hair = '#ddd3fb', hairDark = '#b3a3e6', hood = '#54449c', hoodDark = '#3d3177', trim = '#b9a8ff';
  const tunic = '#463a86', tunicDark = '#352b6a', leather = '#8d5b45', leatherDark = '#6d4334', pink = '#ff7ac6', dark = '#302957';
  px(0, 8, 32, 8, hair); px(8, 0, 8, 8, hair); px(16, 0, 8, 8, blush, 0.03);
  px(8, 8, 8, 8, skin, 0.03);
  px(8, 8, 8, 2, hair); px(8, 10, 2, 1, hair); px(13, 10, 3, 1, hairDark); px(8, 11, 1, 4, hairDark); px(15, 11, 1, 5, hairDark);
  px(9, 12, 1, 1, '#ffffff', 0); px(10, 12, 1, 1, '#6a4be0', 0); px(13, 12, 1, 1, '#6a4be0', 0); px(14, 12, 1, 1, '#ffffff', 0);
  px(9, 11, 2, 1, hairDark, 0); px(13, 11, 2, 1, hairDark, 0);
  px(9, 13, 1, 1, blush, 0); px(14, 13, 1, 1, blush, 0); px(11, 14, 2, 1, '#c97f78', 0);
  px(24, 8, 8, 8, hairDark); px(0, 13, 32, 3, hairDark); px(8, 13, 8, 3, skin, 0.03); px(9, 13, 1, 1, blush, 0); px(14, 13, 1, 1, blush, 0); px(11, 14, 2, 1, '#c97f78', 0); px(8, 13, 1, 2, hairDark); px(15, 13, 1, 3, hairDark);
  px(40, 0, 8, 8, hood); px(43, 0, 2, 8, hoodDark);
  px(32, 8, 8, 8, hood); px(48, 8, 8, 8, hood); px(56, 8, 8, 8, hood);
  px(32, 13, 8, 3, hoodDark); px(48, 13, 8, 3, hoodDark); px(56, 12, 8, 4, hoodDark);
  px(39, 8, 1, 8, trim); px(48, 8, 1, 8, trim); px(40, 8, 8, 1, trim); px(40, 9, 1, 7, hood); px(47, 9, 1, 7, hood); px(40, 7, 8, 1, trim);
  px(16, 16, 24, 16, tunic); px(20, 20, 8, 12, tunic); px(32, 20, 8, 12, tunic);
  px(23, 20, 2, 7, trim); px(20, 26, 8, 1, tunicDark); px(16, 27, 24, 2, leather); px(23, 27, 2, 2, '#ffd36b'); px(16, 29, 24, 3, tunicDark); px(20, 31, 8, 1, trim); px(32, 31, 8, 1, trim);
  px(22, 20, 1, 1, skin, 0); px(23, 20, 2, 1, skin, 0); px(25, 20, 1, 1, skin, 0);
  px(16, 36, 24, 3, hood); px(20, 32, 8, 4, hood); px(20, 39, 2, 1, hood); px(26, 39, 2, 1, hood); px(32, 39, 8, 2, hood); px(16, 38, 24, 1, trim); px(23, 36, 2, 2, pink, 0.03);
  px(20, 38, 2, 1, hood); px(26, 38, 2, 1, hood); px(20, 39, 2, 1, trim); px(26, 39, 2, 1, trim); g.clearRect(22, 38, 4, 2);
  [[40, 16], [32, 48]].forEach(([u, v]) => {
    px(u, v + 4, 14, 12, tunic); px(u + 4, v, 6, 4, hood); px(u, v + 8, 14, 1, trim); px(u, v + 9, 14, 2, skin, 0.03); px(u, v + 11, 14, 3, leather); px(u, v + 12, 14, 1, leatherDark); px(u, v + 14, 14, 2, skin, 0.03);
  });
  [[40, 32], [48, 48]].forEach(([u, v]) => { px(u, v + 4, 14, 2, hood); px(u, v + 6, 14, 1, trim); px(u + 4, v, 3, 4, hood); });
  [[0, 16], [16, 48]].forEach(([u, v]) => {
    px(u, v + 4, 16, 12, dark); px(u + 4, v, 8, 4, dark); px(u, v + 10, 16, 6, leather); px(u, v + 10, 16, 1, trim); px(u, v + 13, 16, 1, leatherDark); px(u, v + 15, 16, 1, leatherDark); px(u + 8, v, 4, 4, leatherDark);
  });
  return c;
}

function shadowSkin() {
  const c = document.createElement('canvas');
  c.width = c.height = 64;
  const g = c.getContext('2d');
  const paint = (x, y, w, h) => {
    for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) {
      const n = hash(i, j, 7), star = hash(i, j, 11) > 0.93, k = 50 + n * 16;
      g.fillStyle = star ? (n > 0.5 ? '#d8ceff' : '#a08cf0') : `rgb(${Math.round(k)},${Math.round(k * 0.88)},${Math.round(k * 1.75)})`;
      g.fillRect(i, j, 1, 1);
    }
  };
  paint(0, 0, 32, 16); paint(0, 16, 56, 16); paint(16, 48, 32, 16);
  g.fillStyle = '#3d3478'; g.fillRect(8, 8, 8, 8);
  g.fillStyle = '#e6deff'; [[10, 9, 4, 1], [13, 10, 1, 2], [11, 12, 2, 1], [11, 14, 2, 1]].forEach((r) => g.fillRect(...r));
  return c;
}

function paintFace(target, source) {
  if (!target || !source) return;
  const g = target.getContext('2d');
  target.width = target.height = 8;
  g.imageSmoothingEnabled = false;
  g.drawImage(source, 8, 8, 8, 8, 0, 0, 8, 8);
  g.drawImage(source, 40, 8, 8, 8, 0, 0, 8, 8);
}

function normaliseSkin(image) {
  const w = image.naturalWidth || image.width, h = image.naturalHeight || image.height;
  if (w < 64 || (w !== h && w !== h * 2) || w % 64) return null;
  const c = document.createElement('canvas');
  c.width = c.height = 64;
  const g = c.getContext('2d', { willReadFrequently: true });
  g.imageSmoothingEnabled = false;
  g.drawImage(image, 0, 0, 64, w === h ? 64 : 32);
  if (w !== h) {
    const flip = (sx, sy, dx, dy, fw, fh) => { g.save(); g.translate(dx + fw, dy); g.scale(-1, 1); g.drawImage(c, sx, sy, fw, fh, 0, 0, fw, fh); g.restore(); };
    [[0, 16, 16, 48], [40, 16, 32, 48]].forEach(([sx, sy, dx, dy]) => {
      flip(sx + 4, sy, dx + 4, dy, 4, 4); flip(sx + 8, sy, dx + 8, dy, 4, 4);
      flip(sx + 8, sy + 4, dx, dy + 4, 4, 12); flip(sx + 4, sy + 4, dx + 4, dy + 4, 4, 12); flip(sx, sy + 4, dx + 8, dy + 4, 4, 12); flip(sx + 12, sy + 4, dx + 12, dy + 4, 4, 12);
    });
    const hat = g.getImageData(32, 0, 32, 16).data;
    let opaque = true;
    for (let i = 3; i < hat.length; i += 4) if (hat[i] < 128) { opaque = false; break; }
    if (opaque) g.clearRect(32, 0, 32, 16);
  }
  const probe = g.getImageData(54, 20, 2, 12).data;
  let slim = w === h;
  for (let i = 3; i < probe.length; i += 4) if (probe[i] > 10) slim = false;
  return { canvas: c, slim };
}

const WORLD_VS = `#version 300 es
layout(location=0) in vec3 aP; layout(location=1) in vec3 aN; layout(location=2) in vec2 aUV; layout(location=3) in vec4 aC;
uniform mat4 uVP, uM, uLVP; out vec3 vN, vW; out vec2 vUV; out vec4 vC, vL;
void main(){ vec4 w=uM*vec4(aP,1.); vW=w.xyz; vN=mat3(uM)*aN; vUV=aUV; vC=aC; vL=uLVP*w; gl_Position=uVP*w; }`;
const WORLD_FS = `#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 vN, vW; in vec2 vUV; in vec4 vC, vL; out vec4 o;
uniform sampler2D uA, uB; uniform sampler2DShadow uSh; uniform int uMode; uniform float uReveal, uTheme, uDim, uGlow; uniform vec4 uCell; uniform vec3 uEye, uKey, uMoonPos, uMoonCol;
float hash(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y); }
void main(){
  vec4 c=vec4(vC.rgb,1.); float em=vC.a;
  if(uMode==0){ float h=hash(floor(vUV+.01)*.137+3.); c.rgb*=.86+.26*h; }
  if(uMode==1){
    ivec2 t=ivec2(clamp(floor(vUV*64.),0.,63.)); vec4 a=texelFetch(uA,t,0), b=texelFetch(uB,t,0);
    float th=hash(vec2(t)*.173+1.7)*.45+clamp(vW.y/2.3,0.,1.)*.5; float r=uReveal*1.12;
    c=r>th?b:a; if(uReveal<1.&&abs(r-th)<.07&&max(a.a,b.a)>.5){ c=vec4(uMoonCol,1.); em=1.; }
  }
  if(uMode==2) { c=texture(uA,uCell.xy+vUV*uCell.zw); em=.62; }
  if(uMode==4) { o=texture(uA,vUV); return; }
  if(c.a<.5) discard;
  vec3 n=normalize(gl_FrontFacing?vN:-vN);
  float nl=max(dot(n,uKey),0.), sh=0.;
  vec3 p=vL.xyz*.5+.5; p.z-=.0022+.004*(1.-nl);
  for(int x=-1;x<=1;x++) for(int y=-1;y<=1;y++) sh+=texture(uSh,vec3(p.xy+vec2(x,y)/1024.,p.z));
  sh/=9.; if(any(lessThan(p.xy,vec2(0.)))||any(greaterThan(p.xy,vec2(1.)))) sh=1.;
  vec3 m=normalize(uMoonPos-vW), v=normalize(uEye-vW);
  vec3 amb=mix(vec3(.43,.39,.54),vec3(.35,.40,.56),uTheme)*(.8+.3*n.y);
  vec3 key=mix(vec3(1.0,.93,.93),vec3(.86,.94,1.02),uTheme)*nl*sh;
  float rim=pow(1.-max(dot(n,v),0.),3.);
  vec3 back=uMoonCol*(max(dot(n,m),0.)*(n.y>.9?.34:.95)+rim*.42)*uDim;
  vec3 col=c.rgb*(amb+key*(.62+.38*uDim)+back);
  col=mix(col,c.rgb*(1.08+uGlow),em);
  float fog=smoothstep(12.,30.,length(uEye-vW)); col=mix(col,mix(vec3(.075,.065,.13),vec3(.05,.07,.13),uTheme),fog*.8);
  o=vec4(col,1.);
}`;
const DEPTH_FS = `#version 300 es
precision highp float; in vec2 vUV; uniform sampler2D uB; uniform int uMode; out vec4 o;
void main(){ if(uMode==1&&texelFetch(uB,ivec2(clamp(floor(vUV*64.),0.,63.)),0).a<.5) discard; o=vec4(1.); }`;
const SKY_VS = `#version 300 es
void main(){ vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2); gl_Position=vec4(p*2.-1.,1.,1.); }`;
const SKY_FS = `#version 300 es
precision highp float; out vec4 o; uniform vec2 uRes, uPar; uniform float uTime, uTheme, uDim; uniform vec2 uMoonS; uniform vec3 uMoonCol;
float hash(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y); }
void main(){
  vec2 q=gl_FragCoord.xy/uRes; float asp=uRes.x/uRes.y;
  vec3 top=mix(vec3(.040,.036,.066),vec3(.028,.040,.074),uTheme), low=mix(vec3(.125,.088,.215),vec3(.066,.106,.205),uTheme);
  vec3 c=mix(low,top,smoothstep(-.1,.8,q.y));
  vec2 d=(q-uMoonS)*vec2(asp,1.); c+=uMoonCol*exp(-length(d)*2.7)*.27*uDim;
  for(int i=0;i<2;i++){ float s=i==0?170.:96.; vec2 g=(q*vec2(asp,1.)+uPar*(i==0?.012:.03))*s; vec2 id=floor(g); float h=hash(id+float(i)*17.);
    if(h>.988){ float tw=.55+.45*sin(uTime*(.6+h*2.)+h*900.); vec2 f=abs(fract(g)-.5); float r=i==0?.17:.13; c+=step(max(f.x,f.y),r)*tw*(i==0?.42:.8)*mix(vec3(.85,.8,1.),vec3(1.,.72,.88),hash(id+5.)); } }
  o=vec4(c+(hash(gl_FragCoord.xy)-.5)/200.,1.);
}`;
const MOON_VS = `#version 300 es
uniform mat4 uVP; uniform vec3 uPos, uR, uU; uniform float uRad; out vec2 q;
void main(){ vec2 p=vec2(gl_VertexID&1,gl_VertexID>>1)*2.-1.; q=p*1.9; gl_Position=uVP*vec4(uPos+(uR*q.x+uU*q.y)*uRad,1.); }`;
const MOON_FS = `#version 300 es
precision highp float; in vec2 q; out vec4 o; uniform vec3 uCol; uniform float uPhase, uFlash, uWave, uTheme, uTime; uniform vec2 uHit;
float hash(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y); }
void main(){
  float N=30.; vec2 p=(floor(q*N)+.5)/N; float r=length(p), tr=length(q); float lit=clamp(uPhase,0.,1.);
  vec3 acc=vec3(0.); float al=0.;
  float halo=exp(-max(tr-1.,0.)*4.2)*(1.-smoothstep(1.3,1.88,tr)); acc=uCol*halo*(.28*lit+.55*uFlash);
  if(r<1.){
    float a=0.; vec3 cr[6]=vec3[6](vec3(-.40,.30,.20),vec3(.32,.44,.12),vec3(.20,-.20,.26),vec3(-.40,-.42,.13),vec3(.64,-.02,.08),vec3(-.06,.66,.08));
    float rimc=0.; for(int i=0;i<6;i++){ float d=length(p-cr[i].xy); a=max(a,step(d,cr[i].z)); rimc=max(rimc,step(d,cr[i].z+.035)*step(cr[i].z,d)*step(.0,p.y-cr[i].y)); }
    vec3 violet=mix(vec3(.60,.36,.86),vec3(.38,.42,.86),uTheme); float sh=smoothstep(-.75,1.05,dot(p,normalize(vec2(-.75,-.65)))+(hash(floor(q*N)*.31)-.5)*.16);
    vec3 c=mix(uCol*1.03,violet,floor(sh*6.)/6.*.72); c*=1.-a*.15; c+=rimc*.055; c*=.965+.07*hash(floor(q*N)*.17+2.);
    float edge=sqrt(max(0.,1.-p.y*p.y)); float term=(1.-2.*lit)*edge; float on=lit<=.001?0.:step(term,p.x);
    vec3 dark=vec3(.115,.105,.165)*(1.-a*.18)+uCol*.05*smoothstep(.86,1.,r);
    if(on>.5&&lit<.999) c+=smoothstep(.10,0.,p.x-term)*.22;
    acc=mix(dark,c,on); al=1.;
    float w=abs(length(p-uHit)-uWave*2.1); acc+=vec3(1.,.9,.97)*smoothstep(.10,.0,w)*(1.-uWave)*step(.001,uWave)*.75;
    acc=mix(acc,vec3(1.,.93,.98),uFlash*exp(-length(p-uHit)*1.7));
  }
  o=vec4(acc,al);
}`;
const POINT_VS = `#version 300 es
layout(location=0) in vec4 aP; layout(location=1) in vec4 aC; uniform mat4 uVP; uniform float uPx; out vec4 c; flat out float soft;
void main(){ gl_Position=uVP*vec4(aP.xyz,1.); c=aC; soft=aP.w<0.?1.:0.; gl_PointSize=clamp(abs(aP.w)*uPx/gl_Position.w,1.,360.); }`;
const POINT_FS = `#version 300 es
precision highp float; in vec4 c; flat in float soft; out vec4 o; void main(){ float a=c.a; if(soft>.5){ float d=length(gl_PointCoord-.5)*2.; a*=pow(max(0.,1.-d),2.2); } o=vec4(c.rgb*a,0.); }`;

function createScene(canvas, icons, hooks, firstSkin) {
  const gl = canvas.getContext('webgl2', { antialias: true, alpha: false, preserveDrawingBuffer: true });
  if (!gl) return null;
  const program = (vs, fs) => {
    const p = gl.createProgram();
    [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]].forEach(([type, source]) => {
      const s = gl.createShader(type);
      gl.shaderSource(s, source); gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
      gl.attachShader(p, s);
    });
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
    const u = {};
    for (let i = 0; i < gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); i++) { const n = gl.getActiveUniform(p, i).name; u[n] = gl.getUniformLocation(p, n); }
    return { p, u };
  };
  const world = program(WORLD_VS, WORLD_FS), depth = program(WORLD_VS, DEPTH_FS), sky = program(SKY_VS, SKY_FS), moonP = program(MOON_VS, MOON_FS), points = program(POINT_VS, POINT_FS);
  const mesh = (data) => {
    const vao = gl.createVertexArray(), vbo = gl.createBuffer();
    gl.bindVertexArray(vao); gl.bindBuffer(gl.ARRAY_BUFFER, vbo); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STATIC_DRAW);
    [[3, 0], [3, 3], [2, 6], [4, 8]].forEach(([n, at], i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, 48, at * 4); });
    return { vao, count: data.length / 12 };
  };
  const texture = (source, linear) => {
    const t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, linear ? gl.LINEAR_MIPMAP_LINEAR : gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, linear ? gl.LINEAR : gl.NEAREST);
    if (linear) gl.generateMipmap(gl.TEXTURE_2D);
    return t;
  };

  const platform = (deep) => {
    const cells = new Map(), cs = 0.5, key = (x, y, z) => `${x},${y},${z}`;
    for (let y = 0; y > -9; y--) for (let x = -7; x < 7; x++) for (let z = -7; z < 7; z++) {
      const r = Math.hypot(x + 0.5, z + 0.5), n = hash(x, z, deep ? 9 : 4);
      const limit = y === 0 ? 6.4 : y === -1 ? 6.0 - n * 0.5 : 6.2 + y * 0.72 - n * 1.5;
      if (r < limit) cells.set(key(x, y, z), [x, y, z]);
    }
    const out = [];
    const tones = deep ? ['#474863', '#41425d', '#4e4f6e', '#3b3c56'] : ['#777391', '#716d8b', '#7d7996', '#6c7681'];
    const under = deep ? ['#2f3048', '#383956'] : ['#5f5a76', '#6b5a5c'];
    cells.forEach(([x, y, z]) => {
      const has = (a, b, c) => !cells.has(key(x + a, y + b, z + c));
      const pick = hash(x, z, y + 20), set = y === 0 ? tones : under;
      const color = hex(set[Math.floor(pick * set.length)]);
      pushBox(out, x * cs, (y - 1) * cs, z * cs, cs, cs, cs, color, 0, [has(0, 0, 1), has(0, 0, -1), has(-1, 0, 0), has(1, 0, 0), has(0, 1, 0), has(0, -1, 0)]);
    });
    const u = 1 / 16, glow = hex(deep ? '#8fd3ff' : '#b9a8ff'), pink = hex(deep ? '#b9a8ff' : '#ff7ac6');
    const inlay = (x, z, c, e) => pushBox(out, x * u, 0.002, z * u, u, 0.012, u, c, e, [1, 1, 1, 1, 1, 0]);
    for (let x = -48; x < 48; x++) for (let z = -48; z < 48; z++) {
      const r = Math.hypot(x + 0.5, z + 0.5);
      if (Math.abs(r - 41) < 0.6 || Math.abs(r - 27) < 0.5) inlay(x, z, glow, 0.9);
    }
    for (let i = 0; i < 8; i++) {
      const a = (i / 8) * TAU + Math.PI / 2, cx = Math.round(Math.cos(a) * 34), cz = Math.round(Math.sin(a) * 34), lit = i <= 4 ? i / 4 : (8 - i) / 4;
      for (let x = -4; x < 4; x++) for (let z = -4; z < 4; z++) {
        const fx = x + 0.5, fz = z + 0.5, r = Math.hypot(fx, fz);
        if (r > 4) continue;
        const edge = Math.sqrt(16 - fz * fz) * (1 - 2 * lit), on = i <= 4 ? fx > edge : -fx > edge;
        if (on && lit > 0) inlay(cx + x, cz + z, pink, 1); else if (r > 3) inlay(cx + x, cz + z, glow, 0.55); else inlay(cx + x, cz + z, hex('#1c1c24'), 0.3);
      }
    }
    if (deep) {
      [[-2.55, -1.3, 1.5], [-2.2, -1.75, 0.95], [-2.75, -0.75, 0.6], [2.45, -1.45, 1.1], [2.75, -0.95, 0.65], [2.1, -1.9, 0.55], [-2.9, 0.6, 0.35], [2.85, 0.7, 0.4]].forEach(([x, z, h], i) => {
        pushBox(out, x, 0, z, 0.25, h, 0.25, hex(i % 2 ? '#a48bff' : '#c7b9ff'), 0.4); pushBox(out, x + 0.0625, h, z + 0.0625, 0.125, 0.125, 0.125, hex('#efeaff'), 0.7);
      });
    } else {
      const pillar = (x, z, n) => {
        for (let i = 0; i < n; i++) pushBox(out, x + (i % 2 ? 0.03 : 0), i * 0.5, z, 0.5, 0.5, 0.5, hex(i % 2 ? '#7d7996' : '#918ca8'));
        pushBox(out, x - 0.0625, 0, z - 0.0625, 0.625, 0.19, 0.625, hex('#6d6986'));
      };
      pillar(-2.65, -1.6, 4); pillar(2.1, -1.9, 2);
      pushBox(out, -2.55, 2, -1.5, 0.3, 0.06, 0.3, hex('#2a2834')); pushBox(out, -2.52, 2.06, -1.47, 0.24, 0.28, 0.24, hex('#ffd9a0'), 1); pushBox(out, -2.55, 2.34, -1.5, 0.3, 0.06, 0.3, hex('#2a2834'));
      for (let i = 0; i < 46; i++) {
        const a = Math.PI * (0.92 + hash(i, 2) * 1.16), r = 2.2 + hash(i, 3) * 0.75, x = Math.cos(a) * r, z = Math.sin(a) * r, h = 0.1 + hash(i, 5) * 0.17;
        pushBox(out, x, 0, z, 0.0625, h, 0.0625, hex(i % 3 ? '#6f9c7c' : '#557f69')); if (i % 9 === 0) pushBox(out, x - 0.04, h, z - 0.04, 0.13, 0.1, 0.13, hex('#ff9ad4'), 0.35);
      }
    }
    return mesh(out);
  };
  const platforms = [platform(false), platform(true)];
  const boxMesh = (x, y, z, w, h, d, color, e = 0) => { const o = []; pushBox(o, x, y, z, w, h, d, hex(color), e); return mesh(o); };
  const rocks = [['#7a7694', '#5f5a76'], ['#4a4b66', '#343550']].map(([a, b]) => { const o = []; pushBox(o, -0.25, -0.2, -0.25, 0.5, 0.4, 0.5, hex(a)); pushBox(o, -0.4, -0.12, -0.12, 0.2, 0.26, 0.3, hex(b)); pushBox(o, 0.05, 0.08, -0.05, 0.3, 0.25, 0.25, hex(b)); return mesh(o); });
  const P = 1 / 16;
  const part = (u, v, w, h, d, x, y, z, grow) => {
    const o = [];
    pushBox(o, (x - grow) * P, (y - grow) * P, (z - grow) * P, (w + 2 * grow) * P, (h + 2 * grow) * P, (d + 2 * grow) * P, [1, 1, 1], 0, null, skinRects(u, v, w, h, d));
    return mesh(o);
  };
  const arms = (slim) => { const w = slim ? 3 : 4, rx = slim ? -2 : -3; return { armR: [part(40, 16, w, 12, 4, rx, -10, -2, 0), part(40, 32, w, 12, 4, rx, -10, -2, 0.27)], armL: [part(32, 48, w, 12, 4, -1, -10, -2, 0), part(48, 48, w, 12, 4, -1, -10, -2, 0.27)] }; };
  const armSets = [arms(false), arms(true)];
  const body = {
    head: [part(0, 0, 8, 8, 8, -4, 0, -4, 0), part(32, 0, 8, 8, 8, -4, 0, -4, 0.5)],
    torso: [part(16, 16, 8, 12, 4, -4, 12, -2, 0), part(16, 32, 8, 12, 4, -4, 12, -2, 0.3)],
    legR: [part(0, 16, 4, 12, 4, -2, -12, -2, 0), part(0, 32, 4, 12, 4, -2, -12, -2, 0.25)],
    legL: [part(16, 48, 4, 12, 4, -2, -12, -2, 0), part(0, 48, 4, 12, 4, -2, -12, -2, 0.25)],
  };
  const cape = (() => {
    const o = [];
    pushBox(o, -5 * P, -16 * P, -P, 10 * P, 16 * P, P, hex('#5a48b8'));
    const inside = (x, y, t) => { const s = (a, b, c) => (a[0] - c[0]) * (b[1] - c[1]) - (b[0] - c[0]) * (a[1] - c[1]); const p = [x, y], d = [s(p, t[0], t[1]), s(p, t[1], t[2]), s(p, t[2], t[0])]; return d.every((v) => v >= 0) || d.every((v) => v <= 0); };
    for (let i = 0; i < 20; i++) for (let j = 0; j < 32; j++) {
      const x = 47 - ((i + 0.5) / 20) * 46, y = ((j + 0.5) / 32) * 74 - 12;
      const tone = Math.hypot(x - 40, y - 7) < 5 ? '#ff7ac6' : inside(x, y, [[24, 4], [24, 33], [5.5, 43.5]]) ? '#d8ceff' : inside(x, y, [[24, 4], [42.5, 43.5], [24, 33]]) ? '#a792ff' : null;
      if (tone) pushBox(o, (-5 + i / 2) * P, (-(j + 1) / 2) * P, -1.12 * P, P / 2, P / 2, 0.2 * P, hex(tone), 0.25);
    }
    return mesh(o);
  })();
  const bow = (() => {
    const o = [];
    for (let i = -9; i <= 9; i++) { const z = 3.4 * (1 - (i / 9) ** 2), grip = Math.abs(i) < 2, tip = Math.abs(i) > 7; pushBox(o, -0.55 * P, (i - 0.5) * P, (z - 0.7) * P, 1.1 * P, 1.05 * P, (grip ? 1.7 : 1.4) * P, hex(grip ? '#6d4334' : tip ? '#ff7ac6' : i % 2 ? '#d6ccff' : '#b9a8ff'), grip ? 0 : 0.35); }
    return mesh(o);
  })();
  const stick = boxMesh(-0.5, 0, -0.5, 1, 1, 1, '#f3efff', 0.7);
  const arrowMesh = (() => { const o = []; pushBox(o, -0.4 * P, -0.4 * P, 0, 0.8 * P, 0.8 * P, 13 * P, hex('#8d5b45')); pushBox(o, -0.9 * P, -0.9 * P, 12.5 * P, 1.8 * P, 1.8 * P, 2 * P, hex('#ff9ad4'), 1); pushBox(o, -1.4 * P, -0.2 * P, 0.3 * P, 2.8 * P, 0.4 * P, 2.6 * P, hex('#efeaff')); pushBox(o, -0.2 * P, -1.4 * P, 0.3 * P, 0.4 * P, 2.8 * P, 2.6 * P, hex('#efeaff')); return mesh(o); })();
  const flat = [0.01, 0.01, 0.01, 0.01], full = [0, 0, 1, 1];
  const tileMesh = (() => { const o = []; pushBox(o, -0.5, -0.5, -0.09, 1, 1, 0.18, [1, 1, 1], 0, null, [full, full, flat, flat, flat, flat]); return mesh(o); })();
  const tagMesh = (() => { const o = []; pushBox(o, -0.5, -0.5, 0, 1, 1, 0.001, [1, 1, 1], 0, [1, 0, 0, 0, 0, 0], [full, full, flat, flat, flat, flat]); return mesh(o); })();

  const COLS = 5, ROWS = 4, CELL = 128;
  const atlasCanvas = document.createElement('canvas');
  atlasCanvas.width = COLS * CELL; atlasCanvas.height = ROWS * CELL;
  const ag = atlasCanvas.getContext('2d');
  icons.forEach((icon, i) => {
    ag.save(); ag.translate((i % COLS) * CELL, Math.floor(i / COLS) * CELL);
    ag.fillStyle = '#6a50f0'; ag.fillRect(0, 0, CELL, CELL); ag.strokeStyle = '#b9a8ff'; ag.lineWidth = 10; ag.strokeRect(0, 0, CELL, CELL);
    ag.translate(25, 25); ag.scale(78 / 96, 78 / 96); ag.strokeStyle = '#ffffff'; ag.lineWidth = 7; ag.stroke(new Path2D(icon.path)); ag.restore();
  });
  const atlas = texture(atlasCanvas, true);
  const tagCanvas = document.createElement('canvas');
  tagCanvas.height = 48;
  let tagTexture = null, tagName = '', tagWide = 1;
  const paintTag = () => {
    const g = tagCanvas.getContext('2d');
    g.font = '42px "Jersey 10", monospace'; tagCanvas.width = Math.ceil(g.measureText(tagName).width) + 28; tagWide = tagCanvas.width / 48;
    g.clearRect(0, 0, tagCanvas.width, 48); g.fillStyle = 'rgba(14,14,18,.72)'; g.fillRect(0, 0, tagCanvas.width, 48); g.fillStyle = '#ffffff'; g.font = '42px "Jersey 10", monospace'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText(tagName, tagCanvas.width / 2, 25);
    if (tagTexture) gl.deleteTexture(tagTexture);
    tagTexture = texture(tagCanvas, true);
  };
  paintTag();
  if (document.fonts && document.fonts.load) document.fonts.load('42px "Jersey 10"').then(() => { if (!dead) paintTag(); }).catch(() => {});

  const SH = 1024, shadowTex = gl.createTexture(), shadowFb = gl.createFramebuffer();
  gl.bindTexture(gl.TEXTURE_2D, shadowTex);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.DEPTH_COMPONENT24, SH, SH, 0, gl.DEPTH_COMPONENT, gl.UNSIGNED_INT, null);
  [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE], [gl.TEXTURE_COMPARE_FUNC, gl.LEQUAL], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]].forEach(([k, v]) => gl.texParameteri(gl.TEXTURE_2D, k, v));
  gl.bindFramebuffer(gl.FRAMEBUFFER, shadowFb); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, shadowTex, 0); gl.drawBuffers([gl.NONE]); gl.readBuffer(gl.NONE); gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  const keyDir = norm([-0.55, 0.8, 1.15]);
  const e = 4.2;
  const lightVP = mul([1 / e, 0, 0, 0, 0, 1 / e, 0, 0, 0, 0, -1 / 12, 0, 0, 0, -1, 1], lookAt(keyDir.map((v, i) => v * 12 + [0, 0.6, 0][i]), [0, 0.6, 0]));

  const MAXP = 1400, pdata = new Float32Array(MAXP * 8), pvao = gl.createVertexArray(), pvbo = gl.createBuffer(), blank = gl.createVertexArray();
  gl.bindVertexArray(pvao); gl.bindBuffer(gl.ARRAY_BUFFER, pvbo); gl.bufferData(gl.ARRAY_BUFFER, pdata.byteLength, gl.DYNAMIC_DRAW);
  gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 4, gl.FLOAT, false, 32, 0); gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 32, 16);

  const motes = Array.from({ length: 90 }, (_, i) => ({ a: hash(i, 1) * TAU, r: 1.2 + hash(i, 2) * 5, y: hash(i, 3) * 6 - 1.5, s: 0.08 + hash(i, 4) * 0.2, z: 0.018 + hash(i, 6) * 0.03 }));
  const debris = Array.from({ length: 15 }, (_, i) => ({ a: (i / 15) * TAU + hash(i, 8) * 0.4, r: 4.2 + hash(i, 9) * 4.5, y: -2 + hash(i, 10) * 4.6, s: 0.35 + hash(i, 11) * 0.85, k: hash(i, 12) }));
  let bursts = [], arrows = [];
  const burst = (at, n, color, speed, life, gravity = 2.4, size = 0.05) => { if (calm) return; for (let i = 0; i < n; i++) { const a = Math.random() * TAU, u = Math.random() * 2 - 1, k = Math.sqrt(1 - u * u), v = speed * (0.35 + Math.random()); bursts.push({ p: [...at], v: [Math.cos(a) * k * v, u * v, Math.sin(a) * k * v], c: color, life, age: 0, g: gravity, s: size * (0.6 + Math.random()) }); } };

  const MOON_R = 4.7, moonPos = [2.2, 3.0, -16];
  let dead = false, raf = 0, last = 0, time = 0, calm = false, visible = true, dirty = true;
  let skins = [texture(firstSkin), null], slim = true, pendingSlim = null, outer = true, reveal = 1;
  skins[1] = skins[0];
  let theme = 0, themeTarget = 0, platformIndex = 0, flip = null, panel = 0, panelTarget = 0, narrow = false;
  let moonBase = hex('#ff7ac6'), wave = 0, flash = 0, hit = [0, 0], moonPhase = 1;
  let after = null, calling = false, callClock = 0, emote = null, spin = 0, spinV = 0, idleFor = 9, revealSpin = 0, capeSwing = 0, bowShown = 0;
  const pointer = { x: 0, y: 0, in: false, down: false, moved: 0, lx: 0, t: 0, downAt: 0 };
  const cam = { ang: 0, pitch: 0.1, dist: 9, x: 0, y: 1.18, z: 0, sx: 0, sy: 0, push: 0 };
  let look = { y: 0, p: 0 }, tiles = new Map(), launch = null, goal = 0, hover = null, VP = I(), eye = [0, 0, 9], charScreen = null, charTop = 0;

  const pose = () => ({ y: 0, yaw: 0, lean: 0, bank: 0, twist: 0, hy: 0, hp: 0, hr: 0, rx: 0, ry: 0, rz: -0.06, lx: 0, ly: 0, lz: 0.06, gr: 0, gl: 0, gz: 0, sq: 1, draw: 0, bow: 0, nock: 0 });
  const archery = (p, raise, draw, yaw, bank) => {
    p.yaw = lerp(p.yaw, yaw, raise); p.bank = bank * raise; p.lx = lerp(p.lx, -Math.PI / 2, raise); p.ly = lerp(p.ly, 0.93, raise); p.lz = lerp(p.lz, 0, raise);
    const pull = lerp(0.93, 0.08, draw); p.rx = lerp(p.rx, -Math.PI / 2, raise); p.ry = lerp(p.ry, pull, raise); p.rz = lerp(p.rz, 0, raise);
    p.hy = lerp(p.hy, 1.15, raise); p.hp = lerp(p.hp, -0.02, raise); p.gz = 0.2 * raise; p.bow = raise; p.draw = draw;
  };
  const EMOTES = {
    wave: { time: 2.1, apply(p, t) { const w = smooth(0, 0.28, t) * (1 - smooth(1.75, 2.1, t)); p.rz = lerp(p.rz, -2.55 + Math.sin(t * 13) * 0.32, w); p.rx *= 1 - w; p.hr = -0.14 * w; p.y += Math.abs(Math.sin(t * 6.5)) * 0.03 * w; p.lean = -0.03 * w; } },
    jump: { time: 1.25, apply(p, t, s) {
      const crouch = smooth(0, 0.16, t) * (1 - smooth(0.16, 0.24, t)), air = clamp((t - 0.2) / 0.72, 0, 1), land = smooth(0.9, 0.97, t) * (1 - smooth(0.97, 1.22, t));
      p.y += 4 * air * (1 - air) * 0.95; p.yaw += TAU * smooth(0, 1, air); p.sq = 1 - 0.16 * crouch - 0.13 * land + 0.05 * Math.sin(air * Math.PI);
      const w = Math.sin(air * Math.PI); p.rz -= 1.9 * w; p.lz += 1.9 * w; p.gr = 0.5 * w; p.gl = -0.5 * w; p.gz = 0.1 * w;
      if (!s.a && t > 0.2) { s.a = 1; burst([0, 0.05, 0], 14, [0.6, 0.55, 0.8], 1.1, 0.6, 1.6); } if (!s.b && t > 0.92) { s.b = 1; burst([0, 0.05, 0], 26, [0.75, 0.66, 1], 1.8, 0.7, 2.2); }
    } },
    bow: { time: 2.5, apply(p, t, s) {
      const raise = smooth(0, 0.4, t) * (1 - smooth(2.05, 2.5, t)), draw = smooth(0.45, 1.1, t) * (t < 1.4 ? 1 : 0); archery(p, raise, draw, 0.42, 0.24); p.nock = t < 1.4 ? smooth(0.2, 0.4, t) : 0;
      if (!s.a && t > 1.4) { s.a = 1; s.fire = 1; }
    } },
    flip: { time: 1.3, apply(p, t) { const air = clamp((t - 0.1) / 1.05, 0, 1), w = Math.sin(air * Math.PI); p.y += w * 0.95; p.rz -= 1.3 * w; p.lz += 1.3 * w; p.gr = 0.35 * w; p.gl = -0.35 * w; p.hp += 0.35 * w; p.sq = 1 - 0.14 * smooth(1.12, 1.17, t) * (1 - smooth(1.17, 1.3, t)); } },
  };

  const moonColor = () => mix3(moonBase, [0.76, 0.70, 1], theme * 0.85);
  const project = (p) => { const q = point(VP, p); return [(q[0] / q[3]) * 0.5 + 0.5, 0.5 - (q[1] / q[3]) * 0.5, q[3]]; };
  const play = (name) => { if (launch || flip) return; emote = { name, t: 0, s: {} }; dirty = true; };

  const step = (dt) => {
    time += calm ? 0 : dt; idleFor += dt;
    theme = calm ? themeTarget : damp(theme, themeTarget, 3.2, dt);
    panel = calm ? panelTarget : damp(panel, panelTarget, 6, dt);
    if (flip) { flip.t += dt / 1.2; if (flip.t >= 0.5) platformIndex = flip.to; if (flip.t >= 1) { flip = null; burst([0, 0.05, 0], 40, moonColor(), 2.3, 0.9, 2); } }
    if (reveal < 1) { reveal = calm ? 1 : Math.min(1, reveal + dt / 1.7); revealSpin = smooth(0, 1, reveal) * TAU * 2; if (pendingSlim !== null && reveal > 0.5) { slim = pendingSlim; pendingSlim = null; } if (reveal >= 1) { revealSpin = 0; skins[0] = skins[1]; burst([0, 1, 0], 46, moonColor(), 2.2, 0.8, 1.2); if (after) { play(after); after = null; } } }
    if (calling && !calm) { callClock += dt; while (callClock > 0.022) { callClock -= 0.022; const a = Math.random() * TAU, r = 1.5 + Math.random() * 0.8, y = Math.random() * 0.6; bursts.push({ p: [Math.sin(a) * r, y, Math.cos(a) * r], v: [-Math.sin(a) * r * 0.62 + Math.cos(a) * 1.1, 1.05, -Math.cos(a) * r * 0.62 - Math.sin(a) * 1.1], c: Math.random() > 0.4 ? [0.73, 0.66, 1] : moonColor(), life: 1.35, age: 0, g: 0, s: 0.055 }); } }
    if (pointer.down) { spinV = damp(spinV, 0, 12, dt); } else { if (calm) spinV = 0; spin += spinV * dt; spinV = damp(spinV, 0, 2.2, dt); if (idleFor > 3.5 || launch) { spin = damp(wrap(spin), 0, 2.4, dt); } }
    flash = damp(flash, 0, 2.6, dt); if (wave > 0) { wave += dt / 1.3; if (wave >= 1) wave = 0; }
    if (emote) { emote.t += dt; if (emote.t >= EMOTES[emote.name].time) emote = null; }
    if (launch) stepLaunch(dt); else moonPhase = calm ? 1 : damp(moonPhase, 1, 3, dt);
    bursts = bursts.filter((b) => { b.age += dt; b.v[1] -= b.g * dt; b.p = b.p.map((v, i) => v + b.v[i] * dt); return b.age < b.life; });
    arrows = arrows.filter((a) => {
      a.t += dt; const before = a.p;
      if (a.to) { const k = clamp(a.t / 0.6, 0, 1); a.p = mix3(a.from, a.to, k * k * 0.35 + k * 0.65); a.d = norm(sub(a.to, a.from)); }
      else { a.v[1] -= 5 * dt; a.p = a.p.map((v, i) => v + a.v[i] * dt); a.d = norm(a.v); }
      for (let i = 0; i < 4; i++) bursts.push({ p: mix3(before, a.p, i / 4), v: [(Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.3, 0], c: [1, 0.55, 0.82], life: 0.55, age: 0, g: 0, s: a.to ? 0.11 : 0.05 });
      if (a.to && a.t >= 0.6) { impact(); return false; }
      return a.t < 1.8;
    });
    if (bursts.length > 1100) bursts.splice(0, bursts.length - 1100);
    tiles.forEach((t, id) => { t.s = calm ? t.on : damp(t.s, t.on, t.on ? 7 : 11, dt); t.h = damp(t.h, hover === id ? 1 : 0, 12, dt); if (!t.on && t.s < 0.02) tiles.delete(id); });
  };
  const impact = () => { flash = 1; wave = 0.001; hit = [-0.12, -0.05]; if (launch) { launch.stage = 'load'; launch.t = 0; hooks.onStage('load'); } };
  const stepLaunch = (dt) => {
    launch.t += dt;
    if (launch.stage === 'aim') { moonPhase = 1 - smooth(0.8, 1.75, launch.t); if (launch.t > 2.1 && !launch.shot) { launch.shot = true; launch.fire = 1; } }
    if (launch.stage === 'load') {
      moonPhase = goal >= 1 ? Math.min(1, damp(moonPhase, 1.05, 2.4, dt)) : damp(moonPhase, goal, 1.6, dt); const k = moonPhase; hooks.onProgress(Math.floor(k * 100)); if (k >= 1) { launch.stage = 'enter'; launch.t = 0; if (!calm) { wave = 0.001; hit = [0, 0]; } hooks.onStage('enter'); }
    }
    if (launch.stage === 'enter' || launch.stage === 'done') { moonPhase = 1; if (launch.stage === 'enter' && launch.t > (calm ? 0.1 : 1.55)) { launch.stage = 'done'; hooks.onStage('done'); } }
  };

  const buildPose = (dt) => {
    const p = pose(), b = time;
    p.y += 0; p.rx = Math.sin(b * 1.35) * 0.05; p.lx = -Math.sin(b * 1.35 + 0.4) * 0.05; p.rz -= 0.03 + Math.sin(b * 1.7) * 0.025; p.lz += 0.03 + Math.sin(b * 1.7) * 0.025; p.lean = Math.sin(b * 1.7) * 0.012; p.twist = Math.sin(b * 0.55) * 0.05; p.sq = 1 + Math.sin(b * 1.7) * 0.006;
    const facing = wrap(spin + revealSpin), awake = pointer.in && !calm && Math.abs(facing) < 1.7;
    let ty = 0, tp = 0;
    if (awake && charScreen) { ty = clamp((pointer.x - charScreen[0]) * 2.6 - facing, -1.05, 1.05); tp = clamp((pointer.y - charTop) * 1.5, -0.6, 0.65); } else if (!calm) { ty = Math.sin(b * 0.42) * Math.sin(b * 0.23) * 0.55; tp = Math.sin(b * 0.31) * 0.08; }
    look.y = damp(look.y, ty, 7, dt); look.p = damp(look.p, tp, 7, dt); p.hy = look.y * 0.85; p.hp = look.p; p.twist += look.y * 0.15; p.yaw = 0;
    if (pointer.down && pointer.moved > 0.01) { p.rz -= Math.min(0.9, Math.abs(spinV) * 0.09); p.lz += Math.min(0.9, Math.abs(spinV) * 0.09); }
    if (emote) EMOTES[emote.name].apply(p, emote.t, emote.s);
    if (launch && !calm) {
      const t = launch.t, aim = launch.stage === 'aim', raise = aim ? smooth(0.1, 0.8, t) : launch.stage === 'load' ? 1 - smooth(0.5, 1.2, t) * 0.999 : 0.001, draw = aim && !launch.shot ? smooth(0.85, 1.8, t) : 0;
      const shake = draw > 0.98 ? Math.sin(t * 60) * 0.008 : 0; const turned = aim ? raise : 1; archery(p, raise, draw, 1.4, 0.2 + shake); p.yaw = 1.4 * turned; if (!aim) { p.hy = lerp(1.1, p.hy, 0); p.hp = -0.2; p.yaw = lerp(1.4, 1.75, smooth(0.6, 1.4, launch.stage === 'load' ? t : 9)); } p.nock = aim && !launch.shot ? smooth(0.5, 0.8, t) : 0;
    }
    return p;
  };

  const resize = () => {
    const w = canvas.clientWidth, h = canvas.clientHeight, dpr = Math.min(window.devicePixelRatio || 1, 2);
    narrow = w < 760;
    const W = Math.max(1, Math.round(w * dpr)), H = Math.max(1, Math.round(h * dpr));
    if (canvas.width !== W || canvas.height !== H) { canvas.width = W; canvas.height = H; dirty = true; }
  };

  const render = (dt) => {
    const W = canvas.width, H = canvas.height, asp = W / H;
    const flipBump = flip ? Math.sin(clamp(flip.t, 0, 1) * Math.PI) : 0;
    const active = launch && !calm, inLaunch = active && launch.stage !== 'done' && launch.stage !== 'enter';
    const goal = { ang: inLaunch ? (narrow ? 0.1 : 0.27) : (pointer.in && !calm ? -(pointer.x - 0.5) * 0.16 : 0), pitch: inLaunch ? 0.015 : 0.1 + (pointer.in && !calm ? (pointer.y - 0.5) * 0.07 : 0), dist: (inLaunch ? 10.4 : 8.5) + flipBump * 5 + (narrow ? 1.6 : 0) - panel * (narrow ? -3.4 : 0.1), x: inLaunch ? (narrow ? 0.75 : clamp(0.45 + (1.6 - asp) * 2.4, 0.45, 1.5)) : 0, y: (inLaunch ? 1.6 : 0.98) - flipBump * 0.8 };
    const k = calm ? 999 : inLaunch ? 2.6 : 4.5;
    ['ang', 'pitch', 'dist', 'x', 'y'].forEach((n) => { cam[n] = damp(cam[n], goal[n], n === 'dist' && flip ? 9 : k, dt); });
    const pushing = launch && (launch.stage === 'enter' || launch.stage === 'done');
    cam.push = pushing ? (calm ? 1 : launch.stage === 'done' ? 1 : smooth(0, 1.55, launch.t) ** 1.5) : calm ? 0 : damp(cam.push, 0, 4, dt);
    const target = [cam.x, cam.y, 0];
    eye = [cam.x + Math.sin(cam.ang) * Math.cos(cam.pitch) * cam.dist, cam.y + Math.sin(cam.pitch) * cam.dist, Math.cos(cam.ang) * Math.cos(cam.pitch) * cam.dist];
    if (cam.push > 0.001) { const u = cam.push; eye = mix3(eye, [moonPos[0], moonPos[1], moonPos[2] + 4], u); eye[1] += Math.sin(u * Math.PI) * 2.4; eye[0] += Math.sin(u * Math.PI) * 0.9; target.splice(0, 3, ...mix3(target, moonPos, smooth(0, 0.5, u))); }
    const near = 0.1, far = 80, f = 1 / Math.tan((narrow ? 40 : 32) * Math.PI / 360), free = 1 - cam.push;
    const shiftX = narrow ? 0 : -panel * 0.29 * free, shiftY = (narrow ? 0.2 + panel * 0.26 : 0.02) * free;
    const proj = [f / asp, 0, 0, 0, 0, f, 0, 0, -shiftX, -shiftY, (far + near) / (near - far), -1, 0, 0, (2 * far * near) / (near - far), 0];
    const view = lookAt(eye, target); VP = mul(proj, view);
    const right = [view[0], view[4], view[8]], up = [view[1], view[5], view[9]], camYaw = Math.atan2(eye[0], eye[2]);

    const p = buildPose(dt), yaw = spin + revealSpin + p.yaw, swingV = Math.abs(spinV) + (emote && emote.name === 'jump' ? 3 : 0) + (reveal < 1 ? 6 : 0);
    capeSwing = damp(capeSwing, clamp(swingV * 0.11, 0, 0.8) + clamp(p.y * 0.4, 0, 0.4), 5, dt);
    const hover3d = calm ? 0 : Math.sin(time * 0.8) * 0.035;
    const root = mul(T(0, p.y + hover3d, 0), RY(yaw), S(1 / Math.sqrt(p.sq), p.sq, 1 / Math.sqrt(p.sq)));
    const upper = mul(root, T(0, 12 * P, 0), RY(p.twist), RX(p.lean), RZ(p.bank), T(0, -12 * P, 0));
    const armY = 22 * P;
    const M = {
      torso: upper, head: mul(upper, T(0, 24 * P, 0), RY(p.hy), RZ(p.hr), RX(p.hp)),
      armR: mul(upper, T(-5 * P, armY, 0), RZ(p.rz), RY(p.ry), RX(p.rx)), armL: mul(upper, T(5 * P, armY, 0), RZ(p.lz), RY(p.ly), RX(p.lx)),
      legR: mul(root, T(-2 * P, 12 * P, 0), RZ(-p.gz), RX(p.gr)), legL: mul(root, T(2 * P, 12 * P, 0), RZ(p.gz), RX(p.gl)),
    };
    const set = { ...body, ...armSets[slim ? 1 : 0] }, list = [];
    Object.keys(M).forEach((n) => { list.push([set[n][0], M[n], 1]); if (outer) list.push([set[n][1], M[n], 1]); });
    const capeOn = tiles.get('Capes'), capeScale = capeOn ? capeOn.s : 0;
    if (capeScale > 0.02) list.push([cape, mul(upper, T(0, 23.7 * P, -2.35 * P), RX(0.13 + Math.sin(time * 2.1) * 0.045 + capeSwing), S(capeScale)), 3]);
    bowShown = p.bow;
    if (bowShown < 0.98) list.push([bow, mul(upper, T(0, 18 * P, (capeScale > 0.3 ? -4.3 : -3.1) * P), RZ(0.75), RY(Math.PI / 2), S(1 - bowShown)), 3]);
    if (bowShown > 0.02) {
      const grip = mul(upper, T(12.6 * P, armY, 6.6 * P), RY(Math.PI / 2), S(bowShown)), bm = mul(grip, T(0, 0, -3.2 * P)); list.push([bow, bm, 3]);
      const nockZ = lerp(-0.2, -8.2, p.draw), nock = point(bm, [0, 0, nockZ * P]).slice(0, 3);
      [9, -9].forEach((y) => list.push([stick, segment(point(bm, [0, y * P, 0]).slice(0, 3), nock, 0.018), 3]));
      const am = mul(bm, T(0, 0, nockZ * P)), firing = (emote && emote.s.fire) || (launch && launch.fire);
      if (p.nock > 0.02) list.push([arrowMesh, mul(am, S(p.nock)), 3]);
      if (firing) {
        const from = point(bm, [0, 0, 0]).slice(0, 3), dir = norm(sub(point(bm, [0, 0, 1]).slice(0, 3), from));
        if (launch && launch.fire) { launch.fire = 0; arrows.push({ from, p: from, to: [moonPos[0] - 0.6, moonPos[1] - 0.25, moonPos[2]], t: 0, d: dir }); } else { emote.s.fire = 0; arrows.push({ p: from, v: dir.map((v) => v * 13), t: 0, d: dir }); }
        burst(from, 16, [1, 0.6, 0.85], 1.6, 0.4, 0);
      }
      if (launch && launch.stage === 'aim' && p.draw > 0) bursts.push({ p: point(am, [0, 0, 14 * P]).slice(0, 3), v: [0, 0, 0], c: moonColor(), life: 0.04, age: 0, g: 0, s: -(0.5 + p.draw * 1.4) });
    }
    const drop = flip ? Math.sin(clamp(flip.t, 0, 1) * Math.PI) : 0, turn = flip ? (flip.t < 0.5 ? smooth(0, 1, flip.t) * Math.PI : (smooth(0, 1, flip.t) - 1) * Math.PI) : 0;
    const ground = mul(T(0, hover3d - drop * 2.5, 0), RX(turn), S(0.7)); list.push([platforms[platformIndex], ground, 0]);
    arrows.forEach((a) => { const m = segment(a.p, a.p.map((v, i) => v + a.d[i]), 1), s = a.to ? 1.6 : 1; list.push([arrowMesh, mul([m[0], m[1], m[2], 0, m[8], m[9], m[10], 0, m[4], m[5], m[6], 0, m[12], m[13], m[14], 1], S(s)), 3]); });

    gl.enable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.depthMask(true);
    gl.bindFramebuffer(gl.FRAMEBUFFER, shadowFb); gl.viewport(0, 0, SH, SH); gl.clear(gl.DEPTH_BUFFER_BIT); gl.useProgram(depth.p); gl.uniformMatrix4fv(depth.u.uVP, false, lightVP); gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, skins[1]); gl.uniform1i(depth.u.uB, 0);
    list.forEach(([m, mat, mode]) => { gl.uniform1i(depth.u.uMode, mode); gl.uniformMatrix4fv(depth.u.uM, false, mat); gl.bindVertexArray(m.vao); gl.drawArrays(gl.TRIANGLES, 0, m.count); });
    gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.viewport(0, 0, W, H); gl.clear(gl.DEPTH_BUFFER_BIT | gl.COLOR_BUFFER_BIT);

    const mc = moonColor(), dim = 0.12 + 0.88 * moonPhase, ms = project(moonPos);
    gl.disable(gl.DEPTH_TEST); gl.useProgram(sky.p); gl.bindVertexArray(blank); gl.uniform2f(sky.u.uRes, W, H); gl.uniform2f(sky.u.uPar, cam.ang * 9 - shiftX * 3, -cam.pitch * 6 + cam.push * 6); gl.uniform1f(sky.u.uTime, time); gl.uniform1f(sky.u.uTheme, theme); gl.uniform1f(sky.u.uDim, dim); gl.uniform2f(sky.u.uMoonS, ms[0], 1 - ms[1]); gl.uniform3fv(sky.u.uMoonCol, mc); gl.drawArrays(gl.TRIANGLES, 0, 3);
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); gl.useProgram(moonP.p); gl.uniformMatrix4fv(moonP.u.uVP, false, VP); gl.uniform3fv(moonP.u.uPos, moonPos); gl.uniform3fv(moonP.u.uR, right); gl.uniform3fv(moonP.u.uU, up); gl.uniform1f(moonP.u.uRad, MOON_R * (1 + flash * 0.03)); gl.uniform3fv(moonP.u.uCol, mc); gl.uniform1f(moonP.u.uPhase, moonPhase); gl.uniform1f(moonP.u.uFlash, flash); gl.uniform1f(moonP.u.uWave, wave); gl.uniform1f(moonP.u.uTheme, theme); gl.uniform2fv(moonP.u.uHit, hit); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); gl.disable(gl.BLEND);

    gl.enable(gl.DEPTH_TEST); gl.useProgram(world.p);
    gl.activeTexture(gl.TEXTURE2); gl.bindTexture(gl.TEXTURE_2D, shadowTex); gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, skins[1]); gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, skins[0]);
    const u = world.u; gl.uniform1i(u.uA, 0); gl.uniform1i(u.uB, 1); gl.uniform1i(u.uSh, 2); gl.uniformMatrix4fv(u.uVP, false, VP); gl.uniformMatrix4fv(u.uLVP, false, lightVP); gl.uniform1f(u.uReveal, reveal); gl.uniform1f(u.uTheme, theme); gl.uniform1f(u.uDim, dim); gl.uniform1f(u.uGlow, 0); gl.uniform3fv(u.uEye, eye); gl.uniform3fv(u.uKey, keyDir); gl.uniform3fv(u.uMoonPos, moonPos); gl.uniform3fv(u.uMoonCol, mc);
    const draw = ([m, mat, mode]) => { gl.uniform1i(u.uMode, mode); gl.uniformMatrix4fv(u.uM, false, mat); gl.bindVertexArray(m.vao); gl.drawArrays(gl.TRIANGLES, 0, m.count); };
    list.forEach(draw);
    debris.forEach((d) => { const a = d.a + time * 0.02 * (d.k > 0.5 ? 1 : -1); draw([rocks[platformIndex], mul(T(Math.sin(a) * d.r, d.y + Math.sin(time * 0.6 + d.k * 9) * 0.16, Math.cos(a) * d.r * 0.8 - 3.2), RY(time * 0.12 * (d.k - 0.5) * 4 + d.k * 6), RX(d.k * 2), S(d.s)), 0]); });

    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, atlas);
    const live = [...tiles.entries()], hide = active ? 1 - smooth(0, 0.6, launch.stage === 'aim' ? launch.t : 9) : 1; let best = null, bestD = 0.05;
    live.forEach(([id, t], i) => {
      const inner = Math.min(live.length, 8), ring = i < 8 ? 0 : 1, n = ring ? live.length - inner : inner, slot = ring ? i - 8 : i; t.slot = calm ? slot / n : damp(t.slot ?? slot / n, slot / n, 3, dt);
      const a = t.slot * TAU + 0.55 + time * (ring ? -0.2 : 0.28), r = ring ? 1.95 : 1.42, y = (ring ? 1.5 : 1.2) - Math.cos(a) * (ring ? 0.95 : 0.52) + Math.sin(time * 1.3 + i) * 0.03;
      const at = [Math.sin(a) * r, y, Math.cos(a) * r], s = 0.27 * t.s * hide * (1 + t.h * 0.35); if (s < 0.005) return;
      const idx = icons.findIndex((q) => q.id === id); gl.uniform4f(u.uCell, (idx % COLS) / COLS, Math.floor(idx / COLS) / ROWS, 1 / COLS, 1 / ROWS);
      draw([tileMesh, mul(T(...at), RY(camYaw + Math.sin(a * 2) * 0.22), RX(-0.08), S(s)), 2]);
      const scr = project(at), d = Math.hypot((scr[0] - pointer.x) * asp, scr[1] - pointer.y); if (pointer.in && !pointer.down && !launch && d < bestD) { bestD = d; best = { id, x: scr[0], y: scr[1] }; }
    });
    const nextHover = best ? best.id : null; if (nextHover !== hover || best) hooks.onHover(best); hover = nextHover;

    const tag = tiles.get('Nametags');
    if (tag && tagName && tag.s > 0.02 && !active) { gl.enable(gl.BLEND); gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA, gl.ZERO, gl.ONE); gl.bindTexture(gl.TEXTURE_2D, tagTexture); draw([tagMesh, mul(T(0, 2.36 + p.y + hover3d, 0), RY(camYaw), S(0.21 * tagWide * tag.s, 0.21 * tag.s, 1)), 4]); gl.disable(gl.BLEND); }

    let n = 0; const put = (pos, size, c, a) => { if (n >= MAXP) return; pdata.set([pos[0], pos[1], pos[2], size, c[0], c[1], c[2], a], n * 8); n++; };
    motes.forEach((m, i) => { const y = ((m.y + time * m.s + 1.5) % 6) - 1.5, a = m.a + time * 0.05; put([Math.sin(a) * m.r, y, Math.cos(a) * m.r - 1], m.z, i % 3 ? [0.73, 0.66, 1] : mc, 0.75 * Math.sin(((y + 1.5) / 6) * Math.PI) * (0.55 + 0.45 * Math.sin(time * 2 + i))); });
    bursts.forEach((b) => put(b.p, b.s < 0 ? b.s : b.s * (1 - (b.age / b.life) * 0.6), b.c, 1 - b.age / b.life));
    if (platformIndex === 0 && !flip) put([-1.68, 1.54 + hover3d, -0.94], -(1.35 + Math.sin(time * 5) * 0.05), [1, 0.72, 0.4], 0.5);
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE); gl.depthMask(false); gl.useProgram(points.p); gl.uniformMatrix4fv(points.u.uVP, false, VP); gl.uniform1f(points.u.uPx, H * f * 0.5); gl.bindVertexArray(pvao); gl.bindBuffer(gl.ARRAY_BUFFER, pvbo); gl.bufferSubData(gl.ARRAY_BUFFER, 0, pdata.subarray(0, n * 8)); gl.drawArrays(gl.POINTS, 0, n); gl.depthMask(true); gl.disable(gl.BLEND);
    charScreen = project([0, 1, 0]); charTop = project([0, 1.75, 0])[1];
  };

  const frame = (now) => {
    raf = requestAnimationFrame(frame);
    const dt = Math.min(0.05, (now - last) / 1000 || 0.016); last = now;
    if (document.hidden || !visible) return;
    resize();
    const busy = launch || !calm || reveal < 1 || flip || dirty || emote || arrows.length || bursts.length;
    if (!busy) return;
    dirty = !!emote; step(dt); render(dt);
  };

  const local = (ev) => { const r = canvas.getBoundingClientRect(); return [(ev.clientX - r.left) / r.width, (ev.clientY - r.top) / r.height]; };
  const overCharacter = (x, y) => { if (!charScreen) return false; const top = project([0, 2.15, 0])[1], bottom = project([0, 0, 0])[1], half = (bottom - top) * 0.3 * (canvas.height / canvas.width); return y > top && y < bottom && Math.abs(x - charScreen[0]) < half; };
  const overMoon = (x, y) => { const c = project(moonPos), r = project([moonPos[0], moonPos[1] + MOON_R, moonPos[2]]); return Math.hypot((x - c[0]) * (canvas.width / canvas.height), y - c[1]) < Math.abs(r[1] - c[1]); };
  const onMove = (ev) => {
    const [x, y] = local(ev);
    if (pointer.down) { const dx = x - pointer.lx, k = 5.2; spin += dx * k; spinV = clamp((dx * k) / Math.max(0.008, (ev.timeStamp - pointer.t) / 1000), -16, 16); pointer.moved += Math.abs(dx); idleFor = 0; }
    pointer.x = x; pointer.y = y; pointer.lx = x; pointer.t = ev.timeStamp; pointer.in = true; dirty = true;
    canvas.style.cursor = pointer.down ? 'grabbing' : hover ? 'pointer' : overCharacter(x, y) ? 'grab' : overMoon(x, y) ? 'pointer' : 'default';
  };
  const onDown = (ev) => { if (launch) return; const [x] = local(ev); pointer.down = true; pointer.moved = 0; pointer.lx = x; pointer.t = ev.timeStamp; spinV = 0; try { canvas.setPointerCapture(ev.pointerId); } catch (_) { pointer.moved = 0; } onMove(ev); };
  const cycle = ['wave', 'jump', 'bow']; let turnIndex = 0;
  const onUp = (ev) => {
    if (!pointer.down) return; pointer.down = false; const [x, y] = local(ev); hooks.onInteract();
    if (pointer.moved < 0.008) { spinV = 0; if (hover) hooks.onTile(hover); else if (overCharacter(x, y)) play(cycle[turnIndex++ % 3]); else if (overMoon(x, y)) strike(x, y); }
    if (ev.pointerType === 'touch') pointer.in = false;
    canvas.style.cursor = 'default';
  };
  const strike = (x, y) => { if (calm) return; const c = project(moonPos), r = Math.abs(project([moonPos[0], moonPos[1] + MOON_R, moonPos[2]])[1] - c[1]); hit = [((x - c[0]) * (canvas.width / canvas.height)) / r, (c[1] - y) / r]; wave = 0.001; flash = 0.45; };
  const onLeave = () => { pointer.in = false; dirty = true; };
  canvas.addEventListener('pointermove', onMove); canvas.addEventListener('pointerdown', onDown); canvas.addEventListener('pointerup', onUp); canvas.addEventListener('pointercancel', onUp); canvas.addEventListener('pointerleave', onLeave);
  const observer = typeof IntersectionObserver === 'function' ? new IntersectionObserver((entries) => { visible = entries[entries.length - 1].isIntersecting; dirty = true; }) : null;
  if (observer) observer.observe(canvas);
  resize(); render(0.016); last = performance.now(); raf = requestAnimationFrame(frame);

  return {
    emote: play,
    setCalm(v) { calm = v; if (v) { emote = null; flip = null; platformIndex = themeTarget; bursts = []; arrows = []; } dirty = true; },
    setMoon(color) { moonBase = hex(color); dirty = true; },
    setTheme(v, instant) { if (themeTarget === v) return; themeTarget = v; if (calm || instant) { platformIndex = v; theme = v; } else { flip = { t: 0, to: v }; emote = { name: 'flip', t: 0, s: {} }; } dirty = true; },
    setPanel(v) { panelTarget = v ? 1 : 0; dirty = true; },
    setOuter(v) { outer = v; dirty = true; },
    setSlim(v) { slim = v; dirty = true; },
    setMods(ids) { ids.forEach((id) => { const t = tiles.get(id); if (t) t.on = 1; else tiles.set(id, { on: 1, s: 0, h: 0 }); }); tiles.forEach((t, id) => { if (!ids.includes(id)) t.on = 0; }); dirty = true; },
    setCalling(v) { calling = v; dirty = true; },
    setName(name) { tagName = name; paintTag(); dirty = true; },
    setSkin(source, isSlim, next) { skins[0] = skins[1]; skins[1] = texture(source); emote = null; after = calm ? null : next || null; if (calm) { skins[0] = skins[1]; slim = isSlim; reveal = 1; } else { reveal = 0; pendingSlim = isSlim; } dirty = true; },
    launch() { emote = null; goal = 0; launch = calm ? { stage: 'load', t: 0 } : { stage: 'aim', t: 0, shot: false }; hooks.onStage(launch.stage); },
    setProgress(v) { goal = v; },
    reset() { launch = null; arrows = []; wave = 0; dirty = true; },
    dispose() { dead = true; cancelAnimationFrame(raf); if (observer) observer.disconnect(); canvas.removeEventListener('pointermove', onMove); canvas.removeEventListener('pointerdown', onDown); canvas.removeEventListener('pointerup', onUp); canvas.removeEventListener('pointercancel', onUp); canvas.removeEventListener('pointerleave', onLeave); },
  };
}

export { createScene, normaliseSkin, paintFace, shadowSkin };
