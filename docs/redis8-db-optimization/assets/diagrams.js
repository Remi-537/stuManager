(function () {
  if (!window.mermaid) return;

  var style = getComputedStyle(document.documentElement);
  var accent = style.getPropertyValue('--accent').trim();
  var accent2 = style.getPropertyValue('--accent2').trim();
  var ink = style.getPropertyValue('--ink').trim();
  var muted = style.getPropertyValue('--muted').trim();
  var rule = style.getPropertyValue('--rule').trim();
  var bg2 = style.getPropertyValue('--bg2').trim();

  mermaid.initialize({
    startOnLoad: true,
    theme: 'base',
    securityLevel: 'loose',
    fontFamily: "'Instrument Sans','Microsoft YaHei','PingFang SC',sans-serif",
    themeVariables: {
      primaryColor: accent,
      primaryTextColor: bg2,
      primaryBorderColor: accent,
      lineColor: muted,
      secondaryColor: accent2,
      tertiaryColor: bg2,
      clusterBkg: bg2,
      clusterBorder: rule,
      fontSize: '13px'
    },
    flowchart: { curve: 'basis', padding: 12, nodeSpacing: 28, rankSpacing: 34 }
  });
})();
