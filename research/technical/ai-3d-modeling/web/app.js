// 鸣潮官方 PMX 交互预览：旋转 / 缩放 / 材质开关与调色（换装可行性验证用）
// 加载器复用 three.js examples/jsm/loaders/MMDLoader.js，不自行实现解析
import * as THREE from 'three';
import { OrbitControls } from './v/jsm/controls/OrbitControls.js';
import { MMDLoader } from './v/jsm/loaders/MMDLoader.js';

const MODELS = [
  { id: 'kanteleila', label: '坎特蕾拉', path: 'models/坎特蕾拉/坎特蕾拉.pmx', cloth: /裙|披肩|花边|饰/ },
  { id: 'cartethyia', label: '卡提希娅', path: 'models/卡提希娅/卡提希娅/卡提希娅.pmx', cloth: /Up_Cloth|Up_Dress|Up_Metal|Down_|Alpha/ },
  { id: 'carlotta',   label: '柯莱塔',   path: 'models/柯莱塔/柯莱塔/柯莱塔.pmx', cloth: /UP_Coat|UP_Metal|Up_Sleeve|Up_Jew|Up_|Down/ },
  { id: 'phoebe',     label: '菲比',     path: 'models/菲比/鸣潮_菲比1.05.pmx', cloth: /裙子|裙子内|上衣|上半身|带子|蕾丝|裤袜|鞋子|帽子/ },
  { id: 'kanteleila_mod', label: '坎特蕾拉·改', path: 'mod/坎特蕾拉_mod/坎特蕾拉_ver2.pmx', cloth: /裙|披肩|花边|饰/ },
];

const BASE = (new URLSearchParams(location.search).get('base') || './');
MODELS.forEach(m => { m.url = BASE.replace(/\/?$/, '/') + m.path; });

const canvas = document.getElementById('c');
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
const scene = new THREE.Scene();
scene.background = new THREE.Color(0x101318);
const camera = new THREE.PerspectiveCamera(35, 1, 1, 800);
camera.position.set(0, 13, 34);
const controls = new OrbitControls(camera, canvas);
controls.target.set(0, 10.5, 0);
controls.enableDamping = true;
controls.dampingFactor = 0.08;
controls.minDistance = 8;
controls.maxDistance = 90;
controls.autoRotateSpeed = 1.2;

scene.add(new THREE.AmbientLight(0xffffff, 1.1));
const d1 = new THREE.DirectionalLight(0xffffff, 1.5); d1.position.set(6, 18, 14); scene.add(d1);
const d2 = new THREE.DirectionalLight(0x99bbff, .7); d2.position.set(-12, 8, -10); scene.add(d2);
const grid = new THREE.GridHelper(40, 20, 0x1d2733, 0x18202a); scene.add(grid);

const loader = new MMDLoader();
let current = null;          // { mesh, mats: [], baseColor: [] }
let currentId = null;
const msg = document.getElementById('msg');
const hud = document.getElementById('hud');
const matsBox = document.getElementById('mats');

function resize() {
  const w = canvas.clientWidth, h = canvas.clientHeight;
  if (canvas.width !== w * renderer.getPixelRatio() || canvas.height !== h * renderer.getPixelRatio()) {
    renderer.setSize(w, h, false);
    camera.aspect = w / h; camera.updateProjectionMatrix();
  }
}
window.addEventListener('resize', resize);

function loadModel(def) {
  if (currentId === def.id) return;
  currentId = def.id;
  document.querySelectorAll('#models button').forEach(b => b.classList.toggle('on', b.dataset.id === def.id));
  msg.textContent = '正在载入 ' + def.label + ' …'; msg.classList.remove('hide');
  hud.textContent = '解析 PMX：' + def.url;
  const t0 = performance.now();
  loader.load(def.url, (mesh) => {
    if (current) { scene.remove(current.mesh); current.mesh.geometry.dispose(); }
    if (mixer) { mixer.stopAllAction(); mixer = null; }
    poseOn = false; if (typeof poseBtn !== 'undefined' && poseBtn) poseBtn.classList.remove('on');
    mesh.position.y = 0;
    scene.add(mesh);
    const mats = Array.isArray(mesh.material) ? mesh.material : [mesh.material];
    current = { mesh, mats, def };
    buildMatList(mats);
    const box = new THREE.Box3().setFromObject(mesh);
    controls.target.set(0, (box.min.y + box.max.y) / 2, 0);
    camera.position.set(0, (box.min.y + box.max.y) / 2 + 2, Math.max(18, (box.max.y - box.min.y) * 1.9));
    controls.update();
    const dt = ((performance.now() - t0) / 1000).toFixed(2);
    const tris = mesh.geometry.index ? mesh.geometry.index.count / 3 : mesh.geometry.attributes.position.count / 3;
    hud.textContent = `${def.label}｜材质 ${mats.length}｜三角面 ${Math.round(tris)}｜渲染 ${dt}s`;
    msg.classList.add('hide');
    window.__MMD_OK = { model: def.label, materials: mats.length, triangles: Math.round(tris), seconds: +dt };
  }, (e) => {
    if (e.total) hud.textContent = '下载中 ' + Math.round(e.loaded / e.total * 100) + '%';
  }, (err) => {
    msg.textContent = '载入失败：' + (err && err.message ? err.message : err);
    window.__MMD_ERR = String(err);
  });
}

function buildMatList(mats) {
  matsBox.innerHTML = '';
  mats.forEach((m, i) => {
    const row = document.createElement('div'); row.className = 'mat';
    const cb = document.createElement('input'); cb.type = 'checkbox'; cb.checked = true;
    cb.onchange = () => { m.visible = cb.checked; };
    const n = document.createElement('span'); n.className = 'n'; n.textContent = m.name || ('材质' + i);
    const t = document.createElement('span'); t.className = 't'; t.textContent = m.map ? '' : '无贴图';
    const col = document.createElement('input'); col.type = 'color';
    const c = m.color ? m.color.getHexString() : 'ffffff';
    col.value = '#' + c;
    col.oninput = () => { m.color && m.color.set(col.value); };
    row.append(cb, n, t, col);
    matsBox.append(row);
  });
}

// 顶部：模型切换
const bar = document.getElementById('models');
MODELS.forEach((d) => {
  const b = document.createElement('button');
  b.textContent = d.label; b.dataset.id = d.id;
  b.onclick = () => loadModel(d);
  bar.append(b);
});

// 第二行：换装验证工具
const tools = document.getElementById('tools');
let poseBtn = null;
function tool(label, fn) {
  const b = document.createElement('button'); b.textContent = label; b.onclick = fn; tools.append(b); return b;
}
const rotBtn = tool('自动旋转', () => {
  controls.autoRotate = !controls.autoRotate;
  rotBtn.classList.toggle('on', controls.autoRotate);
});
tool('隐藏服装（看素体）', () => {
  if (!current) return;
  current.mats.forEach((m) => { if (current.def.cloth.test(m.name)) m.visible = false; });
  [...matsBox.querySelectorAll('input[type=checkbox]')].forEach((cb, i) => { cb.checked = current.mats[i].visible; });
});
tool('全部显示', () => {
  if (!current) return;
  current.mats.forEach((m) => m.visible = true);
  [...matsBox.querySelectorAll('input[type=checkbox]')].forEach((cb) => { cb.checked = true; });
});
poseBtn = tool('骨骼动作自检', () => togglePose());
tool('重置视角', () => {
  if (!current) return;
  const box = new THREE.Box3().setFromObject(current.mesh);
  const cy = (box.min.y + box.max.y) / 2;
  controls.target.set(0, cy, 0);
  camera.position.set(0, cy + 2, Math.max(18, (box.max.y - box.min.y) * 1.9));
  controls.update();
});

// URL 参数：?m=id&hide=cloth&clean=1 用于无人值守截图
const Q = new URLSearchParams(location.search);
if (Q.get('clean') === '1') {
  document.querySelectorAll('.bar,#panel,#hud').forEach(e => e.style.display = 'none');
}
// 骨架自检：用程序化 clip 驱动已有骨骼，验证权重在修改后仍能正常形变
let mixer = null, poseOn = false;
function makePoseClip(mesh) {
  const names = ['左腕', '右腕', '首', '上半身', 'センター'];
  const found = [];
  const bones = mesh.skeleton ? mesh.skeleton.bones : [];
  for (const n of names) { const b = bones.find(x => x.name === n); if (b) found.push(b); }
  if (!found.length) return null;
  const tracks = [];
  found.forEach((b, i) => {
    const q0 = b.quaternion.clone();
    const axis = i % 2 ? new THREE.Vector3(0, 0, 1) : new THREE.Vector3(1, 0, 0);
    const amp = b.name === 'センター' ? 0.08 : 0.45;
    const times = [0, 0.6, 1.2, 1.8];
    const qs = [0, amp, -amp * 0.6, 0].map(a => {
      const q = q0.clone();
      q.multiply(new THREE.Quaternion().setFromAxisAngle(axis, a));
      return q;
    });
    const arr = [];
    qs.forEach(q => arr.push(q.x, q.y, q.z, q.w));
    tracks.push(new THREE.QuaternionKeyframeTrack(b.name + '.quaternion', times, arr));
  });
  return new THREE.AnimationClip('skeleton-selftest', 1.8, tracks);
}
function togglePose(force) {
  if (!current) return;
  poseOn = force === undefined ? !poseOn : force;
  if (poseOn) {
    const clip = makePoseClip(current.mesh);
    if (!clip) { hud.textContent = '未找到可驱动的标准骨骼'; poseOn = false; return; }
    if (!mixer) mixer = new THREE.AnimationMixer(current.mesh);
    mixer.stopAllAction();
    const act = mixer.clipAction(clip);
    act.setLoop(THREE.LoopRepeat, Infinity);
    act.play();
    poseBtn.classList.add('on');
    hud.textContent = '骨架自检播放中：' + clip.tracks.map(t => t.name.replace('.quaternion', '')).join(' / ');
  } else {
    if (mixer) { mixer.stopAllAction(); mixer.setTime(0); }
    poseBtn.classList.remove('on');
  }
}

function animate() {
  resize();
  if (mixer && poseOn) mixer.update(1 / 60);
  controls.update();
  renderer.render(scene, camera);
  requestAnimationFrame(animate);
}
animate();
const startId = Q.get('m');
const startDef = MODELS.find(m => m.id === startId) || MODELS[0];
loadModel(startDef);
if (Q.get('pose') === '1') { setTimeout(() => togglePose(true), 1500); }
if (Q.get('hide') === 'cloth') {
  const iv = setInterval(() => {
    if (current && current.def === startDef) {
      current.mats.forEach(m => { if (startDef.cloth.test(m.name)) m.visible = false; });
      [...matsBox.querySelectorAll('input[type=checkbox]')].forEach((cb, i) => { cb.checked = current.mats[i].visible; });
      clearInterval(iv);
    }
  }, 300);
}
