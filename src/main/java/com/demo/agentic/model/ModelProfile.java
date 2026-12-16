package com.demo.agentic.model;

/**
 * Perfiles de modelo por rol (Día 2 · Sesión 3: Choosing the right models).
 * - FAST: modelo ligero / MoE sin thinking para clasificación o pasos simples.
 * - REASONING: modelo con thinking activado para planificación, arbitraje o decisiones complejas.
 * - EXTRACTION: modelo ajustado a salidas JSON estrictas.
 */
public enum ModelProfile {
    FAST,
    REASONING,
    EXTRACTION
}
