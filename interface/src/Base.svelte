<script>
  import { api } from './lib.js'
  import { erreur, info, montrer, confirmer } from './dialogue.svelte.js'

  let { donnees } = $props()
  const types = [['TEXTE', 'Texte'], ['TEXTE_LONG', 'Texte long'], ['ENTIER', 'Entier'], ['DECIMAL', 'Décimal'],
    ['BOOLEEN', 'Oui / non'], ['DATE', 'Date'], ['DATE_HEURE', 'Date et heure']]
  let schema = $derived(donnees.schema)
  let choisie = $state(0)
  let table = $derived(schema.tables[Math.min(choisie, schema.tables.length - 1)])
  let nouvelle = $state('')
  let utilisateur = $state('root')
  let motDePasse = $state('')
  let creation = $state(false)

  function ajouterTable(e) {
    e.preventDefault()
    const nom = nouvelle.trim()
    if (!nom) return
    if (schema.tables.some((t) => t.nom === nom)) return erreur(`La table « ${nom} » existe déjà.`)
    schema.tables.push({ nom, colonnes: [] })
    choisie = schema.tables.length - 1
    nouvelle = ''
  }

  // Les relations désignent les tables par leur nom : elles suivent le renommage.
  function renommer(champ) {
    const nom = champ.value.trim()
    const ancien = table.nom
    if (!nom || schema.tables.some((t) => t !== table && t.nom === nom)) {
      champ.value = ancien
      if (nom) erreur(`La table « ${nom} » existe déjà.`)
      return
    }
    for (const r of schema.relations) {
      if (r.de === ancien) r.de = nom
      if (r.vers === ancien) r.vers = nom
    }
    table.nom = nom
  }

  async function retirerTable() {
    const nom = table.nom
    if (!(await confirmer('Retirer la table ?', `La table « ${nom} » et ses relations seront retirées.`, 'Retirer'))) return
    schema.relations = schema.relations.filter((r) => r.de !== nom && r.vers !== nom)
    schema.tables.splice(schema.tables.findIndex((t) => t.nom === nom), 1)
    choisie = 0
  }

  const ajouterColonne = () => table.colonnes.push({ nom: '', type: 'TEXTE', taille: '', obligatoire: true, unique: false })

  function ajouterRelation() {
    schema.relations.push({ de: schema.tables[0].nom, type: 'UN_A_PLUSIEURS', vers: schema.tables.at(-1).nom, obligatoire: true })
  }

  const envoi = () => ({ schema: $state.snapshot(schema), utilisateur, motDePasse })

  async function voirSql() {
    try {
      await montrer('schema.sql', (await api('sql', envoi())).sql)
    } catch (e) {
      erreur(e.message)
    }
  }

  async function exporter() {
    try {
      const { chemin } = await api('exporter', envoi())
      if (chemin) await info('Exporté', chemin)
    } catch (e) {
      erreur(e.message)
    }
  }

  async function creer() {
    try {
      const { sql } = await api('sql', envoi())
      if (!(await confirmer(`Créer « ${schema.base} » ?`, 'Voici ce qui sera exécuté sur MariaDB.', 'Créer la base', sql))) return
      creation = true
      await info('C’est fait', (await api('creer-base', envoi())).message)
    } catch (e) {
      erreur(e.message)
    } finally {
      creation = false
    }
  }
</script>

<header>
  <h1>Base de données</h1>
  <label class="champ">Nom de la base <input bind:value={schema.base} placeholder="ma_base" /></label>
</header>

<div class="grille">
  <section class="bloc liste">
    <h3>Tables</h3>
    {#each schema.tables as t, i}
      <button class:actif={t === table} onclick={() => (choisie = i)}>{t.nom}</button>
    {/each}
    <form onsubmit={ajouterTable}>
      <input bind:value={nouvelle} placeholder="ex. : produit" aria-label="Nom de la nouvelle table" />
      <button class="principal petit">Ajouter</button>
    </form>
  </section>

  <section class="bloc">
    {#if table}
      <div class="ligne">
        <label class="champ">Table (la colonne id est ajoutée automatiquement)
          <input value={table.nom} onchange={(e) => renommer(e.currentTarget)} />
        </label>
        <button onclick={retirerTable}>Retirer la table</button>
      </div>
      {#if table.colonnes.length}
        <div class="colonne entete"><span>Nom</span><span>Type</span><span>Taille</span><span>Obligatoire</span><span>Unique</span><span></span></div>
      {/if}
      {#each table.colonnes as c, i}
        <div class="colonne">
          <input bind:value={c.nom} aria-label="Nom de la colonne" />
          <select bind:value={c.type} aria-label="Type">{#each types as [id, nom]}<option value={id}>{nom}</option>{/each}</select>
          <input bind:value={c.taille} aria-label="Taille" />
          <input type="checkbox" bind:checked={c.obligatoire} aria-label="Obligatoire" />
          <input type="checkbox" bind:checked={c.unique} aria-label="Unique" />
          <button class="petit" aria-label="Retirer la colonne" onclick={() => table.colonnes.splice(i, 1)}>✕</button>
        </div>
      {/each}
      <div><button class="bleu" onclick={ajouterColonne}>Ajouter une colonne</button></div>
    {:else}
      <p class="aide">Ajoutez une première table à gauche.</p>
    {/if}
  </section>
</div>

<section class="bloc">
  <h3>Relations <span>ex. : categorie 1 → plusieurs produit</span></h3>
  {#each schema.relations as r, i}
    <div class="relation">
      <select bind:value={r.de} aria-label="Table A">{#each schema.tables as t}<option>{t.nom}</option>{/each}</select>
      <select bind:value={r.type} aria-label="Relation">
        <option value="UN_A_PLUSIEURS">1 → plusieurs</option>
        <option value="PLUSIEURS_A_PLUSIEURS">plusieurs ↔ plusieurs</option>
      </select>
      <select bind:value={r.vers} aria-label="Table B">{#each schema.tables as t}<option>{t.nom}</option>{/each}</select>
      <label><input type="checkbox" bind:checked={r.obligatoire} disabled={r.type !== 'UN_A_PLUSIEURS'} /> Obligatoire</label>
      <button class="petit" aria-label="Retirer la relation" onclick={() => schema.relations.splice(i, 1)}>✕</button>
    </div>
  {/each}
  <div><button disabled={!schema.tables.length} onclick={ajouterRelation}>Ajouter une relation</button></div>
</section>

<section class="bloc">
  <h3>MariaDB</h3>
  <div class="ligne">
    <label class="champ">Utilisateur <input bind:value={utilisateur} /></label>
    <label class="champ">Mot de passe (non enregistré) <input type="password" bind:value={motDePasse} /></label>
  </div>
  <div class="ligne">
    <button onclick={voirSql}>Voir le SQL</button>
    <button onclick={exporter}>Exporter schema.sql…</button>
    <button class="principal" disabled={creation} onclick={creer}>{creation ? 'Création…' : 'Créer la base…'}</button>
  </div>
</section>

<style>
  header { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; flex-wrap: wrap; margin-bottom: 18px; }
  h1 { font-size: 52px; letter-spacing: -.045em; }
  header label { width: 280px; }
  .grille { display: grid; grid-template-columns: 240px minmax(0, 1fr); gap: 14px; margin-bottom: 14px; align-items: start; }
  section + section { margin-top: 14px; }
  .grille section + section { margin-top: 0; }
  .liste > button { text-align: left; border: 0; }
  .liste > button.actif { background: var(--bleu); color: var(--creme); }
  form { display: flex; flex-direction: column; gap: 8px; }
  .colonne { display: grid; grid-template-columns: minmax(110px, 2fr) minmax(120px, 1.4fr) minmax(60px, .7fr) 80px 60px 40px; gap: 8px; align-items: center; justify-items: start; }
  .entete { font-weight: 700; color: var(--doux); font-size: 14px; }
  .relation { display: grid; grid-template-columns: 1fr 1.2fr 1fr auto auto; gap: 8px; align-items: center; }
  .relation label { display: flex; align-items: center; gap: 8px; }
  h3 span { font: 500 14px 'Urbanist', sans-serif; color: var(--doux); margin-left: 8px; }
</style>
