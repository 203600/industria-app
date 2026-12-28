// Reads the list of lesson recordings on the page of a Kaltura Media Gallery. The app runs this again and again,
// because the page fills itself while it loads. Both apps use this file.
(function () {
  var found = {}, items = [];
  function text(node) { return node ? node.textContent.replace(/\s+/g, ' ').trim() : ''; }
  document.querySelectorAll('a[href*="/media/"]').forEach(function (link) {
    var id = (link.getAttribute('href').match(/\/media\/(?:[^?#]*\/)?([01]_[a-z0-9]{8})(?=[\/?#]|$)/) || [])[1];
    if (!id) return;
    var item = found[id];
    if (!item) items.push(item = found[id] = { id: id, title: '', length: '' });
    var box = link.closest('li, article, [class*="galleryItem"], [class*="entry"]') || link;
    var picture = link.querySelector('img') || box.querySelector('img');
    if (!item.length) {
      var times = Array.from(box.querySelectorAll('*')).map(text).filter(function (t) { return /^(\d{1,2}:)?\d{1,2}:\d{2}$/.test(t); });
      item.length = times[0] || '';
    }
    // The picture is a link too, without a title or with only the length.
    [text(link), link.title, text(box.querySelector('.thumb_name_content_link')), picture && picture.alt].forEach(function (name) {
      name = (name || '').trim();
      if (!item.title && name && !/^(\d{1,2}:)?\d{1,2}:\d{2}$/.test(name)) item.title = name;
    });
  });
  // Long lists come in parts.
  var more = Array.from(document.querySelectorAll('a, button')).find(function (button) {
    var name = text(button);
    return button.offsetParent && !button.disabled && (button.classList.contains('endless-scroll-request') || /^(load|show|view) more|^meer (laden|tonen|weergeven)/i.test(name));
  });
  if (more) more.click();
  window.scrollTo(0, document.documentElement.scrollHeight);
  return JSON.stringify({ items: items, more: !!more });
})()
