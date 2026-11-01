(function () {
  var style = getComputedStyle(document.documentElement);
  var accent = style.getPropertyValue('--accent').trim();
  var accent2 = style.getPropertyValue('--accent2').trim();
  var ink = style.getPropertyValue('--ink').trim();
  var muted = style.getPropertyValue('--muted').trim();
  var rule = style.getPropertyValue('--rule').trim();
  var bg2 = style.getPropertyValue('--bg2').trim();
  var warn = style.getPropertyValue('--warn').trim();
  var ok = style.getPropertyValue('--ok').trim();

  // --- Chart: 方案加权评分 ---
  var scoreEl = document.getElementById('chart-scores');
  if (scoreEl) {
    var scoreChart = echarts.init(scoreEl, null, { renderer: 'svg' });
    scoreChart.setOption({
      animation: false,
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, appendToBody: true },
      grid: { left: 128, right: 52, top: 18, bottom: 28 },
      xAxis: {
        type: 'value',
        min: 0,
        max: 5,
        splitNumber: 5,
        axisLabel: { color: muted, fontSize: 11 },
        axisLine: { lineStyle: { color: rule } },
        splitLine: { lineStyle: { color: rule, type: 'dashed' } }
      },
      yAxis: {
        type: 'category',
        inverse: true,
        data: ['方案 A · Spring AI', '方案 B · LangChain4j', '方案 C · Dify / RAGFlow', '方案 D · 自研网关'],
        axisLabel: { color: ink, fontSize: 12, fontWeight: 600 },
        axisLine: { lineStyle: { color: rule } },
        axisTick: { show: false }
      },
      series: [{
        type: 'bar',
        barWidth: 22,
        data: [
          { value: 4.75, itemStyle: { color: accent } },
          { value: 4.45, itemStyle: { color: accent2 } },
          { value: 3.70, itemStyle: { color: warn } },
          { value: 3.20, itemStyle: { color: muted } }
        ],
        label: {
          show: true,
          position: 'right',
          distance: 8,
          fontSize: 12,
          fontWeight: 700,
          color: ink,
          formatter: function (p) { return p.value.toFixed(2); }
        },
        itemStyle: { borderRadius: [6, 6, 6, 6] }
      }]
    });
    window.addEventListener('resize', function () { scoreChart.resize(); });
  }

  // --- Chart: 价值 × 难度矩阵 ---
  var matrixEl = document.getElementById('chart-matrix');
  if (matrixEl) {
    var matrixChart = echarts.init(matrixEl, null, { renderer: 'svg' });
    var pColors = { P0: accent, P1: accent2, P2: warn, P3: muted };
    var points = [
      [2, 5, '知识问答', 34, 'P0'],
      [2, 4, '公告摘要', 24, 'P0'],
      [3, 4.82, '文件解析', 30, 'P0'],
      [3, 4.55, '请假辅助', 28, 'P1'],
      [3, 3.95, '违纪文书', 22, 'P1'],
      [3.95, 5, '奖助预检', 26, 'P1'],
      [3, 4.12, '综测解读', 20, 'P1'],
      [4.22, 4.95, '危机摘要', 22, 'P2'],
      [3, 4.35, '就业抽取', 18, 'P2'],
      [5, 4, '数据问答', 18, 'P2']
    ];
    var seriesData = points.map(function (p) {
      return {
        value: [p[0], p[1], p[3]],
        name: p[2],
        priority: p[4],
        itemStyle: { color: pColors[p[4]], opacity: 0.86 }
      };
    });
    matrixChart.setOption({
      animation: false,
      tooltip: {
        appendToBody: true,
        formatter: function (p) {
          return '<b>' + p.data.name + '</b><br/>优先级：' + p.data.priority +
            '<br/>实现难度：' + p.value[0] + ' / 5' +
            '<br/>业务价值：' + p.value[1].toFixed(2) + ' / 5';
        }
      },
      grid: { left: 62, right: 100, top: 42, bottom: 56 },
      xAxis: {
        type: 'value',
        min: 1,
        max: 5.6,
        name: '实现难度 →',
        nameLocation: 'middle',
        nameGap: 30,
        nameTextStyle: { color: muted, fontSize: 12 },
        axisLabel: { color: muted, fontSize: 11 },
        axisLine: { lineStyle: { color: rule } },
        splitLine: { lineStyle: { color: rule, type: 'dashed' } }
      },
      yAxis: {
        type: 'value',
        min: 1,
        max: 5.6,
        name: '业务价值 →',
        nameLocation: 'middle',
        nameGap: 38,
        nameTextStyle: { color: muted, fontSize: 12 },
        axisLabel: { color: muted, fontSize: 11 },
        axisLine: { lineStyle: { color: rule } },
        splitLine: { lineStyle: { color: rule, type: 'dashed' } }
      },
      series: [{
        type: 'scatter',
        data: seriesData,
        symbolSize: function (val, params) {
          return params.data.value[2];
        },
        label: {
          show: true,
          position: 'right',
          distance: 8,
          fontSize: 11,
          fontWeight: 600,
          color: ink,
          formatter: function (p) { return p.data.name; }
        },
        labelLayout: { hideOverlap: true, moveOverlap: 'shiftY' },
        emphasis: { scale: 1.12, label: { fontWeight: 700 } }
      }],
      graphic: [
        {
          type: 'text',
          left: 78,
          top: 54,
          style: {
            text: '优先落地区：高价值 · 低难度',
            fill: accent,
            fontSize: 11,
            fontWeight: 700
          }
        },
        {
          type: 'text',
          right: 24,
          bottom: 28,
          style: {
            text: '谨慎推进区：高难度 · 高敏感',
            fill: warn,
            fontSize: 11,
            fontWeight: 700,
            textAlign: 'right'
          }
        }
      ]
    });
    window.addEventListener('resize', function () { matrixChart.resize(); });
  }

  // --- Mermaid diagrams ---
  if (window.mermaid) {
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
      flowchart: { curve: 'basis', padding: 12, nodeSpacing: 28, rankSpacing: 34 },
      sequence: { useMaxWidth: true, showSequenceNumbers: true, wrap: true }
    });
  }
})();
