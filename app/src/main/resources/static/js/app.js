// Gallery page: upload, list, delete and restore delivery photos through the /api/photos API.
// Photos are shown only from /api/photos/{id}/image, served by this application (never from storage).

const galleryEl = document.getElementById('gallery');
const deletedEl = document.getElementById('deleted');
const countEl = document.getElementById('gallery-count');
const form = document.getElementById('upload-form');
const messageEl = document.getElementById('upload-message');

async function api(path, options = {}) {
  const res = await fetch(path, options);
  if (!res.ok) {
    let detail = `Request failed (${res.status}).`;
    try { detail = (await res.json()).detail || detail; } catch (_) { /* not JSON */ }
    throw new Error(detail);
  }
  return res.status === 204 ? null : res.json();
}

function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k === 'onclick') node.addEventListener('click', v);
    else node.setAttribute(k, v);
  }
  for (const c of children) if (c != null) node.append(c);
  return node;
}

function photoCard(photo, deleted) {
  const when = new Date(photo.uploadedAt).toLocaleString();
  const details = [photo.deliveryReference, photo.city, photo.uploadedBy].filter(Boolean).join(' · ');
  const action = deleted
    ? el('button', { class: 'secondary', onclick: () => act(() => api(`/api/photos/${photo.id}/restore`, { method: 'POST' })) }, 'Restore')
    : el('button', { class: 'danger', onclick: () => confirm('Delete this photo? It can be restored.') && act(() => api(`/api/photos/${photo.id}`, { method: 'DELETE' })) }, 'Delete');

  return el('article', { class: 'photo' },
    deleted ? el('div', { class: 'placeholder' }, 'Deleted') : el('img', { src: photo.imageUrl, alt: photo.title, loading: 'lazy' }),
    el('div', { class: 'body' },
      el('h3', {}, photo.title),
      photo.description ? el('p', {}, photo.description) : null,
      el('p', { class: 'meta' }, details),
      el('p', { class: 'meta' }, `${when} · ${(photo.sizeBytes / 1024).toFixed(0)} KB`),
      action));
}

async function load() {
  const [photos, deleted] = await Promise.all([api('/api/photos'), api('/api/photos/deleted')]);
  galleryEl.replaceChildren(...(photos.length ? photos.map(p => photoCard(p, false)) : [el('p', { class: 'empty' }, 'No photos yet.')]));
  deletedEl.replaceChildren(...(deleted.length ? deleted.map(p => photoCard(p, true)) : [el('p', { class: 'empty' }, 'Nothing deleted.')]));
  countEl.textContent = `(${photos.length})`;
}

async function act(action) {
  try { await action(); await load(); } catch (e) { alert(e.message); }
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = form.querySelector('button');
  button.disabled = true;
  messageEl.className = 'message';
  messageEl.textContent = 'Uploading...';
  try {
    const photo = await api('/api/photos', { method: 'POST', body: new FormData(form) });
    messageEl.classList.add('ok');
    messageEl.textContent = `Uploaded "${photo.title}".`;
    form.reset();
    await load();
  } catch (e) {
    messageEl.classList.add('error');
    messageEl.textContent = e.message;
  } finally {
    button.disabled = false;
  }
});

load().catch(e => { galleryEl.textContent = e.message; });
