# Tide UI Color Audit & Design System Proposal

## 1. Inventory of Current Color Usage

### Core Layout & Navigation
| Component | Function | Current Color Token |
|-----------|----------|---------------------|
| `Scaffold` | General Background | `MaterialTheme.colorScheme.background` |
| `DockBarSurface` | Bottom Nav Bar Background | `MaterialTheme.colorScheme.surfaceContainerHigh` |
| `ActiveIndicator` | Bottom Nav Selection | `MaterialTheme.colorScheme.primaryContainer` |
| `ExpressiveDockFab` | Main Action Button | `MaterialTheme.colorScheme.primary` |
| `ExpressiveDockFab` | Expanded Options Bg | `MaterialTheme.colorScheme.surfaceContainerHigh` |

### Home Screen Components
| Component | Function | Current Color Token |
|-----------|----------|---------------------|
| `Greeting/Title` | Main Text | `MaterialTheme.colorScheme.onSurface` |
| `Date Label` | Secondary Text | `MaterialTheme.colorScheme.onSurfaceVariant` |
| `Avatar Circle` | User Profile Icon | `MaterialTheme.colorScheme.secondaryContainer` |
| `ReliabilityBanner` | Error Warning Card | `MaterialTheme.colorScheme.errorContainer` |
| `ReliabilityBanner` | Error Icon/Action | `MaterialTheme.colorScheme.error` |
| `FocusCard` | Card Surface | `MaterialTheme.colorScheme.surfaceContainerHigh` |
| `FocusCard` | Category Label Bg | `MaterialTheme.colorScheme.primaryContainer` |
| `NextUpCard` | List Item Surface | `MaterialTheme.colorScheme.surfaceContainer` |

### Forms & Details
| Component | Function | Current Color Token |
|-----------|----------|---------------------|
| `FormSection` | Group Container | `MaterialTheme.colorScheme.surfaceContainerLow` |
| `FormSection` | Section Title | `MaterialTheme.colorScheme.primary` |
| `Detail Hero` | Prominent Info Card | `MaterialTheme.colorScheme.primaryContainer` |
| `TextFields` | Inputs | `MaterialTheme.colorScheme.surfaceVariant` (copy) |
| `TimelineItem` | Status Badge (Done) | `MaterialTheme.colorScheme.primaryContainer` |
| `TimelineItem` | Status Badge (Scheduled) | `MaterialTheme.colorScheme.secondaryContainer` |

---

## 2. Proposed "Elegant Android" Palette (Material 3 Expressive)

We will standardize the app to use a **Deep Indigo & Sage** themed palette.

### Light Theme Tokens
*   **Primary**: `#3F51B5` (Deep Indigo) - For main actions and prominent branding.
*   **Secondary**: `#5C6BC0` (Lighter Indigo) - For supporting components.
*   **Tertiary**: `#00796B` (Teal) - For accents like "New Blueprint".
*   **Background**: `#F8F9FF` (Soft Off-White/Blue tint).
*   **SurfaceContainer**: `#EEF0F8` (Tonal elevation).
*   **SurfaceContainerHigh**: `#E4E7F3` (More prominent surfaces).

### Dark Theme Tokens
*   **Primary**: `#C5CAE9` (Soft Indigo) - High legibility on dark backgrounds.
*   **Secondary**: `#9FA8DA` (Muted Indigo).
*   **Tertiary**: `#80CBC4` (Soft Teal).
*   **Background**: `#1A1C1E` (Deep Grey-Blue).
*   **SurfaceContainer**: `#212327` (Elevation).
*   **SurfaceContainerHigh**: `#2B2D31` (Cards).

---

## 3. Standardization Rules

1.  **NO HARCODED ALPHAS**: Use semantic tokens like `outlineVariant` for borders instead of `.copy(alpha = 0.3f)` where possible.
2.  **GRADIENTS**: Only used in `ActiveIndicator` and `FAB` for "Expressive" depth.
3.  **ALERTS**: Strictly use `errorContainer` and `onErrorContainer` for reliability warnings.
4.  **INPUTS**: Use `OutlinedTextField` with the standard theme colors for consistent focus states.
