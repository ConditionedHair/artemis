import { fallbackIcon, icons } from './icons.js';
import { createScene, normaliseSkin, paintFace, shadowSkin } from './scene.js';
import { View } from './view.js';

const VERSIONS = [
  { name: '1.8.9', note: 'Java 8' },
  { name: '1.21.10', note: 'Java 21, experimental' },
];
const CATEGORIES = ['All', 'HUD', 'Gameplay', 'Visual', 'Performance'];
const NO_CONNECTION = 'The launcher has stopped. Close this window and start it again.';
const named = (base, flag, extra = 'on') => (flag ? `${base} ${extra}`.trim() : base);

const post = async (action, body = {}) => {
  const response = await fetch(action, { method: 'POST', body: JSON.stringify(body) });
  if (!response.ok) throw new Error(await response.text() || 'That didn’t work. Try again.');
};

class Launcher extends View {
  constructor(template, host, mods) {
    super(template, host);
    this.mods = mods.map((mod) => ({ ...mod, path: icons[mod.id] ?? fallbackIcon }));
    this.state = { view: 'home', category: 'All', touched: false, slim: false, outer: true, customSkin: '', skinError: '', stage: null, percent: 0, tip: null, dragging: false, failed: false, copied: '', problem: '', connected: true };
    this.server = null;
    this.face = shadowSkin();
    this.canvasRef = (element) => { this.canvas = element; };
    this.rootRef = (element) => { this.root = element; };
    this.faceRef = (element) => { this.smallFace = element; paintFace(element, this.face); };
    this.bigFaceRef = (element) => { this.bigFace = element; paintFace(element, this.face); };
  }

  start() {
    const events = new EventSource('events');
    events.onmessage = (event) => { this.receive(JSON.parse(event.data)); };
    events.onopen = () => this.setConnected(true);
    events.onerror = () => this.setConnected(false);
  }

  setConnected(connected) {
    if (this.server) this.setState({ connected });
  }

  mount() {
    this.paint();
    try {
      this.scene = createScene(this.canvas, this.mods, {
        onHover: (tip) => this.showTip(tip),
        onTile: () => this.open('mods'),
        onInteract: () => { if (!this.state.touched) this.setState({ touched: true }); },
        onStage: (stage) => this.setState({ stage }),
        onProgress: (percent) => { if (percent !== this.state.percent) this.setState({ percent }); },
      }, this.face);
    } catch (error) {
      console.error(error);
      this.scene = null;
    }
    if (!this.scene) this.setState({ failed: true });
    this.media = window.matchMedia('(prefers-reduced-motion: reduce)');
    this.media.addEventListener('change', () => this.applyCalm());
    this.root.addEventListener('dragover', (event) => {
      event.preventDefault();
      if (!this.state.dragging && !this.state.stage) this.setState({ dragging: true });
    });
    this.root.addEventListener('dragleave', (event) => { if (!this.root.contains(event.relatedTarget)) this.setState({ dragging: false }); });
    this.root.addEventListener('drop', (event) => {
      event.preventDefault();
      this.setState({ dragging: false });
      if (!this.state.stage) this.tryOn(event.dataTransfer?.files[0]);
    });
    window.addEventListener('focus', () => this.request('refresh-mods'));
  }

  receive(next) {
    const previous = this.server;
    this.server = next;
    if (!previous) this.mount();
    this.applyCalm();
    if (previous?.preferences.version !== next.preferences.version) this.withScene((scene) => scene.setTheme(this.versionIndex(), !previous));
    this.syncMods();
    this.followAccount(previous?.account, next.account);
    this.followLaunch(previous?.launch, next.launch);
    this.setState({});
  }

  followAccount(previous, next) {
    const waiting = this.isSigningIn(next), wasWaiting = this.isSigningIn(previous);
    if (waiting !== wasWaiting) this.withScene((scene) => scene.setCalling(waiting));
    if (previous?.status === next.status && previous.name === next.name && previous.skinRevision === next.skinRevision) return;
    const signedIn = next.status === 'SIGNED_IN';
    this.withScene((scene) => scene.setName(signedIn ? next.name : ''));
    if (wasWaiting && signedIn) { this.greet = true; this.open(next.error ? 'account' : 'home'); }
    if (this.state.customSkin && signedIn) return;
    if (signedIn) this.wearAccountSkin(next); else { this.setState({ customSkin: '', skinError: '' }); this.wearShadow(); }
  }

  followLaunch(previous, next) {
    const idle = next.stage === 'IDLE', wasIdle = !previous || previous.stage === 'IDLE';
    if (wasIdle && !idle) {
      this.setState({ view: 'home', percent: 0, tip: null, touched: true });
      this.withScene((scene) => { scene.setPanel(false); scene.launch(); });
    }
    if (!idle) this.withScene((scene) => scene.setProgress(next.progress));
    if (!wasIdle && idle) {
      this.setState({ stage: null, percent: 0 });
      this.withScene((scene) => scene.reset());
      this.request('refresh-mods');
    }
  }

  isSigningIn(account) { return account?.status === 'WAITING' || account?.status === 'CONNECTING'; }

  versionIndex() { return VERSIONS.findIndex((version) => version.name === this.server.preferences.version); }

  isCalm() { return this.server.preferences.reduceMotion || this.media.matches; }

  isEnabled(mod) { return (this.server.enabledMods[this.server.preferences.version] ?? []).includes(mod.id); }

  isAvailable(mod) { return mod.versions.includes(this.server.preferences.version); }

  withScene(action) { if (this.scene) action(this.scene); }

  request(action, body) { return post(action, body).catch((error) => this.setState({ problem: error instanceof TypeError ? '' : error.message })); }

  applyCalm() { this.withScene((scene) => scene.setCalm(this.isCalm())); }

  syncMods() { this.withScene((scene) => scene.setMods(this.mods.filter((mod) => this.isEnabled(mod)).map((mod) => mod.id))); }

  wear(canvas, slim, next) {
    this.face = canvas;
    paintFace(this.smallFace, canvas);
    paintFace(this.bigFace, canvas);
    this.setState({ slim });
    this.withScene((scene) => scene.setSkin(canvas, slim, next));
  }

  wearShadow() { if (!this.shadowed) this.wear(shadowSkin(), false); this.shadowed = true; }

  async wearAccountSkin(account) {
    const image = new Image();
    image.src = `skin?revision=${account.skinRevision}`;
    try { await image.decode(); } catch { this.wearShadow(); return; }
    const skin = normaliseSkin(image);
    if (!skin || this.server.account.skinRevision !== account.skinRevision) return;
    this.shadowed = false;
    this.wear(skin.canvas, account.slim, this.greet ? 'wave' : undefined);
    this.greet = false;
  }

  tryOn(file) {
    if (!file) return;
    const url = URL.createObjectURL(file), image = new Image();
    const reject = () => {
      URL.revokeObjectURL(url);
      this.open('skin');
      this.setState({ skinError: 'That file isn’t a Minecraft skin. Use a 64 × 64 or 64 × 32 PNG.' });
    };
    image.onload = () => {
      const skin = normaliseSkin(image);
      if (!skin) { reject(); return; }
      URL.revokeObjectURL(url);
      this.shadowed = false;
      this.setState({ customSkin: file.name, skinError: '' });
      this.wear(skin.canvas, skin.slim);
    };
    image.onerror = reject;
    image.src = url;
  }

  resetSkin() {
    this.setState({ customSkin: '', skinError: '' });
    if (this.server.account.status === 'SIGNED_IN') this.wearAccountSkin(this.server.account); else this.wearShadow();
  }

  open(view) {
    this.setState({ view, tip: null });
    this.withScene((scene) => scene.setPanel(view !== 'home'));
  }

  showTip(tip) {
    const now = this.state.tip;
    if (!tip) { if (now) this.setState({ tip: null }); return; }
    if (now && now.id === tip.id && Math.abs(now.x - tip.x) < 0.0015 && Math.abs(now.y - tip.y) < 0.0015) return;
    this.setState({ tip });
  }

  setArms(slim) { this.setState({ slim }); this.withScene((scene) => scene.setSlim(slim)); }

  move(name) { this.setState({ touched: true }); this.withScene((scene) => scene.emote(name)); }

  async copyCode() {
    let copied = 'Copied';
    try { await navigator.clipboard.writeText(this.server.account.code); } catch { copied = 'Couldn’t copy'; }
    this.setState({ copied });
    clearTimeout(this.copyTimer);
    this.copyTimer = setTimeout(() => this.setState({ copied: '' }), 1800);
  }

  play() {
    if (this.server.account.status === 'SIGNED_IN') this.request('play', { version: this.server.preferences.version });
    else this.open('account');
  }

  toggleMod(mod) { return this.request('set-mod', { version: this.server.preferences.version, id: mod.id, enabled: !this.isEnabled(mod) }); }

  stageText() {
    if (this.state.stage === 'aim') return 'Taking aim';
    return this.server.launch.detail;
  }

  accountValues() {
    const { account } = this.server;
    const signedIn = account.status === 'SIGNED_IN', waiting = account.status === 'WAITING', connecting = account.status === 'CONNECTING';
    const start = !signedIn && !waiting;
    return {
      signedIn, signedOut: !signedIn, authStart: start, authWaiting: waiting, connecting, authError: account.error ?? '',
      accountTitle: signedIn ? 'Account' : waiting ? 'Approve in your browser' : 'Sign in',
      signInLabel: connecting ? 'Contacting Microsoft' : account.error ? 'Try again' : 'Continue with Microsoft',
      playerName: account.name ?? '', code: account.code ?? '', copyLabel: this.state.copied || 'Copy code',
      beginSignIn: () => this.request('sign-in'), switchAccount: () => this.request('sign-in'), stopSignIn: () => this.request('cancel-sign-in'),
      openPage: () => this.request('open-sign-in-page'), signOut: () => this.request('sign-out'), copyCode: () => this.copyCode(),
      resetLabel: signedIn ? 'Use my account skin' : 'Remove this skin', resetSkin: () => this.resetSkin(),
      skinName: this.state.customSkin || (signedIn ? 'Your account skin' : 'No account skin yet'),
    };
  }

  modValues() {
    const { version } = this.server.preferences, { category } = this.state;
    const usable = this.mods.filter((mod) => this.isAvailable(mod)), on = usable.filter((mod) => this.isEnabled(mod));
    return {
      enabledCount: on.length, modsSummary: `${on.length} of ${usable.length} on for ${version}`,
      categories: CATEGORIES.map((name) => ({ name, active: category === name, className: named('', category === name), pick: () => this.setState({ category: name }) })),
      mods: this.mods.filter((mod) => category === 'All' || mod.category === category).map((mod) => {
        const locked = !this.isAvailable(mod), active = !locked && this.isEnabled(mod);
        return { ...mod, text: locked ? `Only on ${mod.versions.join(' and ')}.` : mod.description, locked, on: active, className: named('al-mod', active), switchClass: named('al-switch', active), toggle: () => this.toggleMod(mod) };
      }),
    };
  }

  values() {
    const state = this.state, { launch, preferences } = this.server;
    const busy = launch.stage !== 'IDLE', home = state.view === 'home' && !busy, calm = this.media ? this.isCalm() : false;
    const panel = (name) => named('al-panel', state.view === name && !busy, 'open');
    const alert = state.connected ? launch.error || state.problem : NO_CONNECTION;
    return {
      ...this.accountValues(), ...this.modValues(),
      canvasRef: this.canvasRef, rootRef: this.rootRef, faceRef: this.faceRef, bigFaceRef: this.bigFaceRef, failed: state.failed,
      rootClass: named('al', calm, 'calm'), topClass: named(named('al-top', state.view !== 'home', 'compact'), busy, 'away'),
      versionsClass: named(named('al-versions', state.view !== 'home', 'boxed'), busy, 'away'), goClass: named('al-go', !home, 'away'),
      hintClass: named('al-hint', !home || state.touched || calm, 'away'),
      navHome: named('', state.view === 'home'), navMods: named('', state.view === 'mods'), navSkin: named('', state.view === 'skin'), meClass: named('al-me', state.view === 'account'),
      goHome: () => this.open('home'), goMods: () => this.open('mods'), goSkin: () => this.open('skin'), goAccount: () => this.open('account'),
      modsClass: panel('mods'), skinClass: panel('skin'), accountClass: panel('account'),
      calm, calmClass: named('al-calm', calm), phoneCalmClass: named('al-row al-phone', calm), toggleCalm: () => this.request('set-reduce-motion', { enabled: !preferences.reduceMotion }),
      version: preferences.version, playLabel: this.server.account.status === 'SIGNED_IN' ? `Play ${preferences.version}` : 'Sign in to play', start: () => this.play(),
      versions: VERSIONS.map((version) => {
        const active = version.name === preferences.version;
        return { ...version, active, className: named('al-version', !active, 'off'), pick: () => { if (!active) this.request('set-version', { version: version.name }); } };
      }),
      customSkin: state.customSkin, skinError: state.skinError, chooseSkin: (event) => { this.tryOn(event.target.files[0]); event.target.value = ''; },
      classicClass: named('', !state.slim), slimClass: named('', state.slim), setClassic: () => this.setArms(false), setSlim: () => this.setArms(true),
      outer: state.outer, outerClass: named('al-row', state.outer), toggleOuter: () => { this.setState({ outer: !state.outer }); this.withScene((scene) => scene.setOuter(!state.outer)); },
      doWave: () => this.move('wave'), doJump: () => this.move('jump'), doBow: () => this.move('bow'),
      tip: state.tip && !busy ? this.mods.find((mod) => mod.id === state.tip.id).name : '', tipStyle: state.tip ? { left: `${state.tip.x * 100}%`, top: `${state.tip.y * 100}%` } : {},
      loading: busy && state.stage !== 'done', cancellable: launch.stage === 'LAUNCHING', stageText: this.stageText(), percent: `${state.percent}%`, cancel: () => this.request('cancel-launch'),
      done: busy && state.stage === 'done', dragging: state.dragging, alert, dismissAlert: () => { this.setState({ problem: '' }); if (launch.error) this.request('dismiss-error'); },
    };
  }
}

const host = document.body.appendChild(document.createElement('div'));
const mods = await fetch('catalogue').then((response) => response.json());
new Launcher(document.getElementById('launcher'), host, mods).start();
