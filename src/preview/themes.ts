export type ThemePresetId = 'slate_dark' | 'warm_studio' | 'amoled' | 'light';
export type AccentId = 'emerald' | 'blue' | 'amber' | 'coral' | 'teal';
export type BoardPaletteId = 'forest' | 'walnut' | 'slate_blue' | 'charcoal';

export interface ThemePreset {
  id: ThemePresetId;
  label: string;
  isLight: boolean;
}

export interface AccentOption {
  id: AccentId;
  label: string;
  color: string;
  onColor: string;
}

export interface BoardPalette {
  id: BoardPaletteId;
  label: string;
  light: string;
  dark: string;
  lastLight: string;
  lastDark: string;
}

export interface CoachPalette {
  isLight: boolean;
  background: string;
  surface: string;
  surfaceElevated: string;
  surfaceHigh: string;
  border: string;
  textPrimary: string;
  textSecondary: string;
  textMuted: string;
  accent: string;
  onAccent: string;
  accentSoft: string;
  accentBlue: string;
  warning: string;
  warningSoft: string;
  mistake: string;
  danger: string;
  dangerSoft: string;
  brilliant: string;
  book: string;
  boardLight: string;
  boardDark: string;
  boardLastLight: string;
  boardLastDark: string;
  boardSelect: string;
  boardHint: string;
}

export const THEME_PRESETS: ThemePreset[] = [
  { id: 'slate_dark', label: 'Slate Dark', isLight: false },
  { id: 'warm_studio', label: 'Warm Studio', isLight: false },
  { id: 'amoled', label: 'AMOLED', isLight: false },
  { id: 'light', label: 'Crisp Light', isLight: true },
];

export const ACCENT_OPTIONS: AccentOption[] = [
  { id: 'emerald', label: 'Emerald', color: '#4FB864', onColor: '#0C1A10' },
  { id: 'blue', label: 'Ocean', color: '#4B8FE8', onColor: '#0A1626' },
  { id: 'amber', label: 'Amber', color: '#E0A326', onColor: '#1F1604' },
  { id: 'coral', label: 'Coral', color: '#E06B58', onColor: '#230D09' },
  { id: 'teal', label: 'Teal', color: '#2DB3A6', onColor: '#071E1B' },
];

export const BOARD_PALETTES: BoardPalette[] = [
  { id: 'forest', label: 'Forest', light: '#DEE3CF', dark: '#6B8A5C', lastLight: '#CDD471', lastDark: '#9BAA42' },
  { id: 'walnut', label: 'Walnut', light: '#E5D2B5', dark: '#9B714C', lastLight: '#DFC76B', lastDark: '#B8993C' },
  { id: 'slate_blue', label: 'Slate', light: '#DDE3EA', dark: '#6E88A3', lastLight: '#9DC3E8', lastDark: '#6B99C7' },
  { id: 'charcoal', label: 'Stone', light: '#D6D5D2', dark: '#73726E', lastLight: '#C4C191', lastDark: '#93905E' },
];

function hexToRgba(hex: string, alpha: number): string {
  const c = hex.replace('#', '');
  const r = parseInt(c.slice(0, 2), 16);
  const g = parseInt(c.slice(2, 4), 16);
  const b = parseInt(c.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

export function buildPalette(
  presetId: ThemePresetId,
  accentId: AccentId,
  boardId: BoardPaletteId,
): CoachPalette {
  const preset = THEME_PRESETS.find((p) => p.id === presetId) ?? THEME_PRESETS[0];
  const accent = ACCENT_OPTIONS.find((a) => a.id === accentId) ?? ACCENT_OPTIONS[0];
  const board = BOARD_PALETTES.find((b) => b.id === boardId) ?? BOARD_PALETTES[0];
  const accentSoft = hexToRgba(accent.color, preset.isLight ? 0.14 : 0.18);

  switch (preset.id) {
    case 'warm_studio':
      return {
        isLight: false,
        background: '#1C1A17',
        surface: '#25221E',
        surfaceElevated: '#2F2B26',
        surfaceHigh: '#3B3630',
        border: '#3E3933',
        textPrimary: '#F2EEE6',
        textSecondary: '#BBB4A7',
        textMuted: '#8C857A',
        accent: accent.color,
        onAccent: accent.onColor,
        accentSoft,
        accentBlue: '#66A4F0',
        warning: '#E6B830',
        warningSoft: 'rgba(230,184,48,0.2)',
        mistake: '#EF8A17',
        danger: '#E05248',
        dangerSoft: 'rgba(224,82,72,0.18)',
        brilliant: '#21B5CC',
        book: '#C8A46E',
        boardLight: board.light,
        boardDark: board.dark,
        boardLastLight: board.lastLight,
        boardLastDark: board.lastDark,
        boardSelect: accent.color,
        boardHint: '#66A4F0',
      };
    case 'amoled':
      return {
        isLight: false,
        background: '#000000',
        surface: '#101214',
        surfaceElevated: '#181B1F',
        surfaceHigh: '#23272C',
        border: '#262A30',
        textPrimary: '#F4F6F8',
        textSecondary: '#AEB6C0',
        textMuted: '#7B838D',
        accent: accent.color,
        onAccent: accent.onColor,
        accentSoft,
        accentBlue: '#65A8FA',
        warning: '#EDC03C',
        warningSoft: 'rgba(237,192,60,0.2)',
        mistake: '#F2922B',
        danger: '#EA5B53',
        dangerSoft: 'rgba(234,91,83,0.18)',
        brilliant: '#2AC0D6',
        book: '#D0AE77',
        boardLight: board.light,
        boardDark: board.dark,
        boardLastLight: board.lastLight,
        boardLastDark: board.lastDark,
        boardSelect: accent.color,
        boardHint: '#65A8FA',
      };
    case 'light':
      return {
        isLight: true,
        background: '#F5F4F0',
        surface: '#FFFFFF',
        surfaceElevated: '#ECEAE4',
        surfaceHigh: '#E0DDD5',
        border: '#D8D4CB',
        textPrimary: '#1A1C1E',
        textSecondary: '#4E555E',
        textMuted: '#757B84',
        accent: accent.color,
        onAccent: accent.onColor,
        accentSoft,
        accentBlue: '#246BCE',
        warning: '#9F7100',
        warningSoft: 'rgba(212,155,0,0.13)',
        mistake: '#C76600',
        danger: '#C2322B',
        dangerSoft: 'rgba(194,50,43,0.11)',
        brilliant: '#0A8599',
        book: '#8C662F',
        boardLight: board.light,
        boardDark: board.dark,
        boardLastLight: board.lastLight,
        boardLastDark: board.lastDark,
        boardSelect: accent.color,
        boardHint: '#246BCE',
      };
    case 'slate_dark':
    default:
      return {
        isLight: false,
        background: '#14171A',
        surface: '#1C2025',
        surfaceElevated: '#252A31',
        surfaceHigh: '#30363F',
        border: '#2F353D',
        textPrimary: '#F0F2F5',
        textSecondary: '#B3BCC7',
        textMuted: '#7F8A96',
        accent: accent.color,
        onAccent: accent.onColor,
        accentSoft,
        accentBlue: '#5FA2F8',
        warning: '#E5B83B',
        warningSoft: 'rgba(229,184,59,0.2)',
        mistake: '#EF8A24',
        danger: '#E5534B',
        dangerSoft: 'rgba(229,83,75,0.18)',
        brilliant: '#26B8CE',
        book: '#C9A66F',
        boardLight: board.light,
        boardDark: board.dark,
        boardLastLight: board.lastLight,
        boardLastDark: board.lastDark,
        boardSelect: accent.color,
        boardHint: '#5FA2F8',
      };
  }
}

export function paletteToCssVars(p: CoachPalette): React.CSSProperties {
  return {
    '--bg': p.background,
    '--surface': p.surface,
    '--surface-el': p.surfaceElevated,
    '--surface-hi': p.surfaceHigh,
    '--border': p.border,
    '--text-1': p.textPrimary,
    '--text-2': p.textSecondary,
    '--text-3': p.textMuted,
    '--accent': p.accent,
    '--on-accent': p.onAccent,
    '--accent-soft': p.accentSoft,
    '--accent-blue': p.accentBlue,
    '--warning': p.warning,
    '--warning-soft': p.warningSoft,
    '--mistake': p.mistake,
    '--danger': p.danger,
    '--danger-soft': p.dangerSoft,
    '--brilliant': p.brilliant,
    '--book': p.book,
  } as React.CSSProperties;
}

export interface PreviewSettings {
  themePreset: ThemePresetId;
  accentId: AccentId;
  boardPaletteId: BoardPaletteId;
  oppElo: number;
  depth: number;
  hashMb: number;
  threads: number;
  oppMs: number;
  liveCoaching: boolean;
  showArrows: boolean;
  explainTerms: boolean;
  level: 0 | 1 | 2;
}

export const DEFAULT_SETTINGS: PreviewSettings = {
  themePreset: 'slate_dark',
  accentId: 'emerald',
  boardPaletteId: 'forest',
  oppElo: 1400,
  depth: 12,
  hashMb: 64,
  threads: 2,
  oppMs: 450,
  liveCoaching: true,
  showArrows: true,
  explainTerms: true,
  level: 0,
};
