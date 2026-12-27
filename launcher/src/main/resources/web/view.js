const HOLE = /\{\{([^}]+)\}\}/g;
const WHOLE_HOLE = /^\{\{([^}]+)\}\}$/;

const lookup = (scope, path) => {
  const value = path.trim().split('.').reduce((from, key) => from?.[key], scope);
  if (value === undefined) throw new Error(`The view has no value for ${path.trim()}`);
  return value;
};

const fill = (scope, text) => {
  const whole = WHOLE_HOLE.exec(text);
  return whole ? lookup(scope, whole[1]) : text.replace(HOLE, (_, path) => lookup(scope, path));
};

const expandText = (text, scope) => text.split(/(\{\{[^}]+\}\})/).filter(Boolean).map((part) => (
  part.startsWith('{{') ? { tag: 'span', namespace: null, attributes: [], children: [{ text: String(fill(scope, part)) }] } : { text: part }
));

const expand = (nodes, scope) => [...nodes].flatMap((node) => {
  if (node.nodeType === Node.TEXT_NODE) return expandText(node.data, scope);
  if (node.nodeType !== Node.ELEMENT_NODE) return [];
  if (node.localName === 'show-if') return fill(scope, node.getAttribute('value')) ? expand(node.childNodes, scope) : [{ text: '' }];
  if (node.localName === 'for-each') {
    const name = node.getAttribute('as');
    return fill(scope, node.getAttribute('list')).flatMap((item) => expand(node.childNodes, { ...scope, [name]: item }));
  }
  const attributes = [...node.attributes].map(({ name, value }) => [name, fill(scope, value)]);
  return [{ tag: node.localName, namespace: node.namespaceURI, attributes, children: expand(node.childNodes, scope) }];
});

const listen = (element, type, handler) => {
  element.handlers ??= {};
  if (!element.handlers[type]) element.addEventListener(type, (event) => element.handlers[type](event));
  element.handlers[type] = handler;
};

const setAttribute = (element, name, value) => {
  if (name === 'ref') {
    if (element.seenBy !== value) value(element);
    element.seenBy = value;
  } else if (name.startsWith('on')) listen(element, name.slice(2), value);
  else if (name === 'style') Object.assign(element.style, value);
  else if (name === 'disabled') element.disabled = value;
  else if (element.getAttribute(name) !== String(value)) element.setAttribute(name, value);
};

const place = (parent, existing, fresh) => {
  if (existing) parent.replaceChild(fresh, existing); else parent.append(fresh);
  return fresh;
};

const patch = (parent, children) => {
  children.forEach((child, index) => {
    const existing = parent.childNodes[index];
    if (child.tag === undefined) {
      if (existing?.nodeType !== Node.TEXT_NODE) place(parent, existing, document.createTextNode(child.text));
      else if (existing.data !== child.text) existing.data = child.text;
      return;
    }
    const namespace = child.namespace ?? 'http://www.w3.org/1999/xhtml';
    const element = existing?.localName === child.tag ? existing : place(parent, existing, document.createElementNS(namespace, child.tag));
    child.attributes.forEach(([name, value]) => setAttribute(element, name, value));
    patch(element, child.children);
  });
  while (parent.childNodes.length > children.length) parent.lastChild.remove();
};

export class View {
  constructor(template, host) {
    this.template = template;
    this.host = host;
    this.state = {};
  }

  setState(change) {
    this.state = { ...this.state, ...change };
    if (this.queued) return;
    this.queued = true;
    queueMicrotask(() => { this.queued = false; this.paint(); });
  }

  paint() { patch(this.host, expand(this.template.content.childNodes, this.values())); }
}
