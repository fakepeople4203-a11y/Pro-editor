package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Pro Editor Liquid Glass Midnight Purple Palette — Deep Midnight, Rich Violet, Electric Purple, Silver, Ice Cyan
val ObsidianBlack = Color(0xFF0E0B1E)          // Deep Midnight Purple (#0E0B1E) — primary background
val SecondaryBackground = Color(0xFF090714)    // Abyssal Midnight — navigation bars, preview matte, top bars
val CharcoalBase = Color(0xFF090714)           // Subtle recessed matte behind cards & toolbars
val CharcoalElevated = Color(0xFF1D1838)       // Frosted Royal Violet (#1D1838) — glass cards, panels, sheets
val CharcoalHigh = Color(0xFF28214A)           // Elevated violet glass controls & unselected chips
val CharcoalHighest = Color(0xFF362E60)        // Pressed surface / strong separator
val CharcoalOutline = Color(0xFF473E76)        // Luminous hairline glass borders & dividers
val CharcoalOutlineSubtle = Color(0xFF2E2852)  // Quiet inner dividers

// Electric Violet Primary Accent & Ice Cyan Blue Secondary Accent
val PrimaryAccent = Color(0xFFA78BFA)          // Electric Violet (#A78BFA)
val PrimaryAccentContainer = Color(0xFF2B2252) // Soft violet glass container
val SecondaryAccent = Color(0xFF67DCEB)        // Subtle Blue-Cyan Highlight (#67DCEB)

// Semantic token aliases mapped cleanly to the Midnight Violet aesthetic
val CoralAccent = PrimaryAccent
val CoralContainer = PrimaryAccentContainer
val StudioCoralPink = PrimaryAccent
val StudioCoralPinkContainer = PrimaryAccentContainer
val SkyCyan = SecondaryAccent
val SkyCyanContainer = Color(0xFF163344)
val ElectricViolet = PrimaryAccent
val ElectricVioletDark = Color(0xFF7C5CE0)
val ElectricVioletContainer = PrimaryAccentContainer
val IndigoAccent = SecondaryAccent

// Typography & Semantic Status Colors (WCAG AA compliant on #101426 and #24233D)
val TextPrimary = Color(0xFFF5F3FF)            // Primary Text (#F5F3FF)
val TextSecondary = Color(0xFFAAA9BE)          // Secondary Text (#AAA9BE)
val TextTertiary = Color(0xFF8C8BA3)           // Subtle metadata
val SuccessEmerald = Color(0xFF34D399)         // Clean emerald status
val WarningAmber = Color(0xFFE7D4A5)           // Champagne Gold warning/unsaved
val ErrorRose = Color(0xFFF87171)              // Crisp coral-red error
val ErrorContainerDark = Color(0xFF3B1E28)
val GoldCreator = Color(0xFFE7D4A5)            // Champagne Gold (#E7D4A5)
val GoldCreatorContainer = Color(0xFF322C24)

// Timeline Track Accents (harmonized with Midnight Navy / Royal Violet palette)
val TrackVideo = Color(0xFFA78BFA)             // Electric Lavender (Video V1 / V2)
val TrackAudio = Color(0xFF67DCEB)             // Ice Cyan (Audio A1 / A2)
val TrackText = Color(0xFFE7D4A5)              // Champagne Gold (Text & Stickers)
val TrackOverlay = Color(0xFF818CF8)           // Soft Indigo (PIP & Image overlays)
