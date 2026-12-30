<script>
  let { racine, fichiers, suite } = $props()

  // Une liste de chemins devient des lignes indentées, chaque dossier écrit une fois.
  let lignes = $derived.by(() => {
    const sommet = new Map()
    for (const chemin of fichiers) {
      let noeud = sommet
      for (const nom of chemin.split('/')) {
        if (!noeud.has(nom)) noeud.set(nom, new Map())
        noeud = noeud.get(nom)
      }
    }
    const sortie = []
    const parcourir = (noeud, niveau, parent) => {
      for (const [nom, enfants] of noeud) {
        const cle = parent + '/' + nom
        sortie.push({ cle, nom, niveau, dossier: enfants.size > 0 })
        parcourir(enfants, niveau + 1, cle)
      }
    }
    parcourir(sommet, 0, '')
    return sortie
  })
</script>

<aside>
  <h3>Aperçu du projet</h3>
  <ul>
    <li><strong>{racine}/</strong></li>
    {#each lignes as l (l.cle)}
      <li style:padding-left="{(l.niveau + 1) * 14}px" class:dossier={l.dossier}>{l.nom}{l.dossier ? '/' : ''}</li>
    {/each}
    <li class="suite">… et {suite}</li>
  </ul>
</aside>

<style>
  aside { background: var(--nuit); color: var(--creme); padding: 24px 20px; position: sticky; top: 0; max-height: calc(100vh - 48px); overflow: auto; }
  :global([data-theme='sombre']) aside { background: var(--surface); }
  ul { list-style: none; margin-top: 14px; font: 13px/1.9 Consolas, monospace; }
  li { white-space: nowrap; }
  .dossier, strong { color: var(--citron); }
  .suite { color: #a3a8c6; }
</style>
