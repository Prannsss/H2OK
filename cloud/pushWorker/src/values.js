// Firestore REST typed values: decoding for reading documents, encoding for the few writes we do.

/** Decodes one typed value ({stringValue: ...}) into a plain JS value. Timestamps stay as RFC 3339 strings. */
export function decodeValue(value) {
  if (value === null || typeof value !== 'object') {
    return null;
  }
  if ('stringValue' in value) return value.stringValue;
  if ('integerValue' in value) return Number(value.integerValue);
  if ('doubleValue' in value) return Number(value.doubleValue);
  if ('booleanValue' in value) return Boolean(value.booleanValue);
  if ('timestampValue' in value) return value.timestampValue;
  if ('referenceValue' in value) return value.referenceValue;
  if ('bytesValue' in value) return value.bytesValue;
  if ('geoPointValue' in value) return { ...value.geoPointValue };
  if ('arrayValue' in value) return (value.arrayValue.values || []).map(decodeValue);
  if ('mapValue' in value) return decodeFields(value.mapValue.fields);
  return null;
}

/** Decodes a `fields` object into a plain object. */
export function decodeFields(fields) {
  const out = {};
  for (const [key, value] of Object.entries(fields || {})) {
    out[key] = decodeValue(value);
  }
  return out;
}

/** Decodes a REST document into { id, path, createTime, updateTime, data }. */
export function decodeDocument(doc) {
  const name = doc.name || '';
  const marker = '/documents/';
  const at = name.indexOf(marker);
  return {
    id: name.slice(name.lastIndexOf('/') + 1),
    path: at >= 0 ? name.slice(at + marker.length) : name,
    createTime: doc.createTime || null,
    updateTime: doc.updateTime || null,
    data: decodeFields(doc.fields),
  };
}

export function stringValue(text) {
  return { stringValue: String(text) };
}

export function timestampValue(iso) {
  return { timestampValue: iso };
}
