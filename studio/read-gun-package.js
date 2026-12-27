// Reads a zip made by the Portal gun animator. Needs fflate: npm install fflate
import {unzipSync, strFromU8} from 'fflate';

const TYPES = {png: 'image/png', mp4: 'video/mp4', webm: 'video/webm', bbmodel: 'application/json', json: 'application/json', ogg: 'audio/ogg'};

/**
 * @param {File|Blob} zip the uploaded file
 * @returns {{id, name, description, artist, animations, glows, hasSounds, hasParticles, model: File, animationsFile: File, texture: File, video: File|null, screenshots: Object<string, File>, thumbnail: File}}
 */
export async function readGunPackage(zip) {
  let files;
  try { files = unzipSync(new Uint8Array(await zip.arrayBuffer())); } catch { throw new Error('This is not a zip file.'); }
  return readGun(files);
}

function readGun(files) {
  if (!files['gun.json']) throw new Error('This zip was not made with the Portal gun animator.');
  const gun = JSON.parse(strFromU8(files['gun.json']));
  if (gun.format !== 'portal-gun' || gun.format_version !== 1) throw new Error('This version of the format is not supported.');
  if (!/^[0-9a-z]{10}$/.test(gun.id ?? '')) throw new Error('The ID is not valid.');
  if (!gun.name?.trim() || !gun.description?.trim()) throw new Error('The name or description is missing.');
  const file = path => {
    if (!path || !files[path]) throw new Error('Missing in the zip: ' + path);
    return new File([files[path]], path.split('/').pop(), {type: TYPES[path.split('.').pop()] ?? 'application/octet-stream'});
  };
  return {
    id: gun.id, name: gun.name.trim().slice(0, 60), description: gun.description.trim().slice(0, 200), artist: gun.artist ?? '', animations: gun.animations ?? [],
    glows: !!gun.glows, hasSounds: (gun.sounds ?? []).length > 0, hasParticles: !!gun.particles,
    model: file(gun.files.model), animationsFile: file(gun.files.animations), texture: file(gun.files.texture),
    video: gun.files.video ? file(gun.files.video) : null, thumbnail: file(gun.files.thumbnail),
    screenshots: Object.fromEntries(Object.entries(gun.files.screenshots).map(([side, path]) => [side, file(path)])),
  };
}

/**
 * Reads many uploads at once: any number of gun zips, and zips that hold gun zips. One bad file does not stop the rest.
 * @param {Iterable<File>} uploads for example input.files of an <input type="file" accept=".zip" multiple>
 * @param {(done: number, total: number) => void} [progress]
 * @returns {Promise<Array<{file: string, gun?: object, error?: string}>>} one entry per gun found
 */
export async function readGunPackages(uploads, progress = () => {}) {
  const results = [], ids = new Set(), queue = [...uploads];
  const add = (file, files) => {
    try {
      const gun = readGun(files);
      if (ids.has(gun.id)) throw new Error('This gun is in the upload twice.');
      ids.add(gun.id); results.push({file, gun});
    } catch (error) { results.push({file, error: error.message}); }
  };
  const open = (file, bytes, depth) => {
    let files;
    try { files = unzipSync(bytes); } catch { results.push({file, error: 'This is not a zip file.'}); return; }
    const inside = Object.keys(files).filter(name => name.toLowerCase().endsWith('.zip') && !name.startsWith('__MACOSX'));
    if (files['gun.json'] || !inside.length || depth > 1) add(file, files);
    else for (const name of inside) open(name.split('/').pop(), files[name], depth + 1);
  };
  for (const [i, upload] of queue.entries()) {
    open(upload.name, new Uint8Array(await upload.arrayBuffer()), 0);
    progress(i + 1, queue.length);
    await new Promise(next => setTimeout(next)); // lets the page redraw between big files
  }
  return results;
}
