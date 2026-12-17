/**
 * The render entry points, registered once by the composition root.
 *
 * Feature modules need to redraw the screen, but the screen needs those same
 * modules to build its markup. This indirection keeps that cycle out of the
 * import graph: modules import `render`, the root registers the real one.
 */

let renderImpl = () => {};
let rerenderModalImpl = () => {};

export function setRenderers({ render, rerenderModalInPlace }) {
  renderImpl = render;
  rerenderModalImpl = rerenderModalInPlace;
}

export const render = (options) => renderImpl(options);
export const rerenderModalInPlace = () => rerenderModalImpl();
