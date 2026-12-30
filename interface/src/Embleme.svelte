<script>
  import formes from './embleme.js'
  let { taille = 32, couleur = 'currentColor' } = $props()
</script>

<svg viewBox="0 0 322.401 309.877" width={taille} height={taille} fill={couleur} aria-hidden="true">{@html formes}</svg>
