/**
 * ANFLIX-managed provider registry.
 *
 * Only add independently audited HTTPS Stremio addons with a clear right to
 * redistribute the streams they expose. No URL/site input is requested from
 * viewers. Deliberately empty until a source is verified for this app.
 *
 * Example format:
 * window.ANFLIX_PROVIDER_REGISTRY = [
 *   { id: "licensed-library", manifestUrl: "https://licensed.example/manifest.json" }
 * ];
 */
window.ANFLIX_PROVIDER_REGISTRY = [];
