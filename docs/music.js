'use strict';

const text = new TextEncoder();
const rate = 44100;
function wav(audio) {
  const channels = Math.min(2, audio.numberOfChannels);
  const bytes = new Uint8Array(44 + audio.length * channels * 2);
  const view = new DataView(bytes.buffer);
  bytes.set(text.encode('RIFF'));
  view.setUint32(4, bytes.length - 8, true);
  bytes.set(text.encode('WAVEfmt '), 8);
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, channels, true);
  view.setUint32(24, audio.sampleRate, true);
  view.setUint32(28, audio.sampleRate * channels * 2, true);
  view.setUint16(32, channels * 2, true);
  view.setUint16(34, 16, true);
  bytes.set(text.encode('data'), 36);
  view.setUint32(40, bytes.length - 44, true);
  for (let c = 0; c < channels; c++) {
    const samples = audio.getChannelData(c);
    for (let i = 0, pos = 44 + 2*c; i < samples.length; i++, pos += 2*channels) {
      const sample = Math.max(-1, Math.min(1, samples[i]));
      view.setInt16(pos, Math.round(sample * (sample < 0 ? 32768 : 32767)), true);
    }
  }
  return bytes;
}

const table = Uint32Array.from({length: 256}, (_, n) => {
  for (let j = 0; j < 8; j++) n = (n >>> 1) ^ ((n & 1) ? 0xedb88320 : 0);
  return n;
});

// ZIP with stored entries. No external scripts or network requests.
function pack(entries) {
  const parts = [], directory = [];
  let offset = 0, size = 0;
  for (const [path, data] of entries) {
    const name = text.encode(path);
    let crc = -1;
    for (let i = 0; i < data.length; i++) crc = (crc >>> 8) ^ table[(crc ^ data[i]) & 255];
    const local = new DataView(new ArrayBuffer(30));
    local.setUint32(0, 0x04034b50, true);
    local.setUint16(4, 20, true);
    local.setUint16(12, 33, true);
    local.setUint32(14, ~crc, true);
    local.setUint32(18, data.length, true);
    local.setUint32(22, data.length, true);
    local.setUint16(26, name.length, true);
    parts.push(local.buffer, name, data);
    const central = new DataView(new ArrayBuffer(46));
    central.setUint32(0, 0x02014b50, true);
    central.setUint16(4, 20, true);
    new Uint8Array(central.buffer).set(new Uint8Array(local.buffer, 4, 26), 6);
    central.setUint32(42, offset, true);
    directory.push(central.buffer, name);
    offset += 30 + name.length + data.length;
    size += 46 + name.length;
  }
  const end = new DataView(new ArrayBuffer(22));
  end.setUint32(0, 0x06054b50, true);
  end.setUint16(8, entries.length, true);
  end.setUint16(10, entries.length, true);
  end.setUint32(12, size, true);
  end.setUint32(16, offset, true);
  return new Blob([...parts, ...directory, end.buffer], {type: 'application/zip'});
}

const file = document.querySelector('#file');
const choose = document.querySelector('#choose');
const save = document.querySelector('#save');
const message = document.querySelector('#status');
// Load the static icon before the file picker opens. Audio stays local.
const icon = fetch('pack.png').then(async response => {
  if (!response.ok) return null;
  const bytes = new Uint8Array(await response.arrayBuffer());
  return bytes[0] === 137 && bytes[1] === 80 ? bytes : null;
}).catch(() => null);
choose.onclick = () => file.click();
file.onchange = async () => {
  const input = file.files[0];
  if (!input) return;
  file.value = '';
  if (save.hasAttribute('href')) URL.revokeObjectURL(save.href);
  save.removeAttribute('href');
  save.hidden = true;
  if (!/\.mp3$/i.test(input.name) || !input.size || input.size > 32*1024*1024) {
    message.textContent = 'Choose a non-empty MP3 up to 32 MB.';
    return;
  }
  choose.disabled = true;
  message.textContent = 'Converting on this device…';
  try {
    const ctx = new OfflineAudioContext(2, 1, rate);
    const audio = await ctx.decodeAudioData(await input.arrayBuffer());
    if (audio.duration > 900) {
      message.textContent = 'Choose a track up to 15 minutes long.';
      return;
    }
    const name = input.name.slice(0, -4).replace(/[<>:"/\\|?*\x00-\x1f§]/g, '').trim().slice(0, 72) || 'Music';
    const meta = {pack: {description: 'Citadel • ' + name, pack_format: 46,
      supported_formats: [46, 75], min_format: 46, max_format: 75}};
    const png = await icon;
    const entries = [['pack.mcmeta', text.encode(JSON.stringify(meta))]];
    if (png) entries.push(['pack.png', png]);
    entries.push(['assets/covsheep/soundtrack.wav', wav(audio)]);
    const zip = pack(entries);
    save.download = 'Citadel - ' + name + '.zip';
    save.href = URL.createObjectURL(zip);
    save.hidden = false;
    message.textContent = name + ' · ' + (zip.size / 1048576).toFixed(1) + ' MB';
  } catch {
    message.textContent = 'Could not decode this MP3. Try another file or a browser with MP3 support.';
  } finally {
    choose.disabled = false;
  }
};
