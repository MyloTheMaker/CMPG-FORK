// Reads a zip made by the Portal gun animator. Needs fflate: npm install fflate
import {unzipSync, strFromU8} from 'fflate';

const TYPES = {png: 'image/png', mp4: 'video/mp4', webm: 'video/webm', bbmodel: 'application/json', json: 'application/json'};

/**
 * @param {File|Blob} zip the uploaded file
 * @returns {{id, name, description, artist, animations, model: File, animationsFile: File, texture: File, video: File|null, screenshots: Object<string, File>, thumbnail: File}}
 */
export async function readGunPackage(zip) {
  let files;
  try { files = unzipSync(new Uint8Array(await zip.arrayBuffer())); } catch { throw new Error('This is not a zip file.'); }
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
    model: file(gun.files.model), animationsFile: file(gun.files.animations), texture: file(gun.files.texture),
    video: gun.files.video ? file(gun.files.video) : null, thumbnail: file(gun.files.thumbnail),
    screenshots: Object.fromEntries(Object.entries(gun.files.screenshots).map(([side, path]) => [side, file(path)])),
  };
}
