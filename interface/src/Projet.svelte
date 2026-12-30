<script>
  import { api } from './lib.js'
  import { erreur } from './dialogue.svelte.js'
  import Embleme from './Embleme.svelte'
  import Arbre from './Arbre.svelte'

  let { donnees, visible, versTables } = $props()

  const etapes = ['Ton projet', 'Tes tables', 'Les conventions', 'C’est parti']
  const conseils = ['Donne un petit nom à ton projet.', 'Voici les données que ton site saura gérer.',
    'Coche les pages à créer.', 'Vérifie, puis lance la fabrication.']
  const technologies = [
    { id: 'CODEIGNITER', nom: 'CodeIgniter 4', detail: 'PHP, structuré', couleur: 'var(--corail)' },
    { id: 'FLIGHT', nom: 'Flight', detail: 'PHP, minimal', couleur: 'var(--jaune)' },
    { id: 'JAVA', nom: 'Java simple', detail: 'Classes et console', couleur: 'var(--rose)' },
    { id: 'SERVLET', nom: 'Servlet', detail: 'Java sur Tomcat', couleur: 'var(--citron)' },
    { id: 'SPRINGBOOT', nom: 'Spring Boot', detail: 'Java, tout inclus', couleur: '#8fd6a8' },
  ]
  const moteurs = [['MARIADB', 'MariaDB', 'root'], ['POSTGRESQL', 'PostgreSQL', 'postgres'], ['SQLITE', 'SQLite', '']]
  const vuesPhp = [['PHP', 'Pages PHP'], ['VUE', 'Vue'], ['REACT', 'React']]
  const vuesJava = [['JSP', 'JSP'], ['THYMELEAF', 'Thymeleaf']]
  const valeur = (id) => donnees.outils.find((o) => o.id === id).valeur

  let etape = $state(0)
  let p = $state({
    nom: '', dossier: valeur('PROJETS'), technologie: 'CODEIGNITER', vuePhp: 'PHP', vueJava: 'JSP',
    moteur: 'MARIADB', utilisateur: 'root', motDePasse: '', existante: false, nouvelleBase: donnees.schema.base,
    baseExistante: '', fichierSqlite: '', connexion: true, inscription: true, compte: '', compteMotDePasse: '',
  })
  let bases = $state([])
  let lue = $state(null)
  let fichiers = $state([])
  let journal = $state([])
  let enCours = $state(false)
  let resultat = $state('')

  let java = $derived(p.technologie === 'JAVA')
  let javaWeb = $derived(p.technologie === 'SERVLET' || p.technologie === 'SPRINGBOOT')
  let existante = $derived(p.existante && !java)
  let affichage = $derived(java ? 'CONSOLE' : javaWeb ? p.vueJava : p.vuePhp)
  let choisie = $derived(technologies.find((t) => t.id === p.technologie))
  let schema = $derived(existante ? (lue?.schema ?? { base: '', tables: [], relations: [] }) : donnees.schema)
  let nomBase = $derived(existante ? schema.base : p.nouvelleBase.trim() || donnees.schema.base)

  const choix = () => ({ ...$state.snapshot(p), affichage, schema: $state.snapshot(donnees.schema) })

  $effect(() => {
    if (!visible) return
    const d = choix()
    lue // la liste change quand la base a été lue
    api('apercu', d).then((r) => (fichiers = r.fichiers)).catch(() => (fichiers = []))
  })

  function moteur([id, , utilisateur]) {
    Object.assign(p, { moteur: id, utilisateur, motDePasse: '' })
    oublier()
  }

  function oublier() {
    lue = null
    bases = []
    p.baseExistante = ''
  }

  async function voirBases() {
    try {
      bases = (await api('bases', choix())).bases
      lue = null
      p.baseExistante = bases[0] ?? ''
      if (!bases.length) await erreur('Aucune base sur ce serveur. Choisissez « Créer une nouvelle base ».')
    } catch (e) {
      erreur(e.message)
    }
  }

  async function parcourir(cle, dossier) {
    const { chemin } = await api('choisir', { dossier, depart: p[cle] || p.dossier })
    if (chemin) {
      p[cle] = chemin
      if (cle === 'fichierSqlite') lue = null
    }
  }

  async function aller(cible) {
    if (etape === 0 && cible > 0 && existante && !lue) {
      try {
        lue = await api('lire', choix())
      } catch (e) {
        return erreur(e.message)
      }
    }
    etape = cible
  }

  async function generer() {
    try {
      await api('generer', choix())
    } catch (e) {
      return erreur(e.message)
    }
    enCours = true
    resultat = ''
    journal = []
    suivre()
  }

  async function suivre() {
    try {
      const r = await api('journal', { depuis: journal.length })
      journal.push(...r.lignes)
      if (!r.fini) return setTimeout(suivre, 500)
      resultat = r.erreur ? 'echec' : 'reussi'
      if (r.erreur) journal.push('', 'Erreur : ' + r.erreur)
    } catch (e) {
      journal.push(e.message)
      resultat = 'echec'
    }
    enCours = false
  }

  function relation(r) {
    return r.type === 'UN_A_PLUSIEURS' ? `${r.de} 1 → plusieurs ${r.vers}` : `${r.de} plusieurs ↔ plusieurs ${r.vers}`
  }
</script>

<svelte:window onbeforeunload={(e) => enCours && e.preventDefault()} />

<header style:--accent={choisie.couleur}>
  <div>
    <h1>{etapes[etape]}</h1>
    <p>{resultat === 'reussi' && etape === 3 ? 'Bravo, ton projet est prêt !' : conseils[etape]}</p>
  </div>
  <ol>
    {#each etapes as nom, i}
      <li class:fait={i <= etape}><button aria-label={nom} disabled={enCours} onclick={() => aller(i)}>{i + 1}</button></li>
    {/each}
  </ol>
  <span class="filigrane"><Embleme taille={230} couleur="var(--citron)" /></span>
</header>

<div class="colonnes">
  <div class="principal-col">
    {#if etape === 0}
      <section class="bloc">
        <label class="champ">Nom du projet <input bind:value={p.nom} placeholder="mon-projet" /></label>
        <div class="ligne">
          <label class="champ">Créer dans <input bind:value={p.dossier} /></label>
          <button onclick={() => parcourir('dossier', true)}>Parcourir…</button>
        </div>
      </section>

      <div class="technos" role="radiogroup" aria-label="Technologie">
        {#each technologies as t}
          <button role="radio" aria-checked={p.technologie === t.id} style:--couleur={t.couleur} onclick={() => (p.technologie = t.id)}>
            <strong>{t.nom}</strong><small>{t.detail}</small>
          </button>
        {/each}
      </div>

      {#if !java}
        <section class="bloc">
          <h3>Affichage</h3>
          <div class="puces">
            {#each javaWeb ? vuesJava : vuesPhp as [id, nom]}
              <button class:actif={affichage === id} onclick={() => (javaWeb ? (p.vueJava = id) : (p.vuePhp = id))}>{nom}</button>
            {/each}
          </div>
          <h3>Base de données</h3>
          <div class="puces">
            {#each moteurs as m}
              <button class:actif={p.moteur === m[0]} onclick={() => moteur(m)}>{m[1]}</button>
            {/each}
          </div>
          {#if p.moteur !== 'SQLITE'}
            <div class="ligne">
              <label class="champ">Utilisateur <input bind:value={p.utilisateur} oninput={oublier} /></label>
              <label class="champ">Mot de passe <input type="password" bind:value={p.motDePasse} oninput={oublier} /></label>
            </div>
          {/if}
          <div class="puces">
            <button class:actif={!p.existante} onclick={() => { p.existante = false; oublier() }}>Créer une nouvelle base</button>
            <button class:actif={p.existante} onclick={() => { p.existante = true; oublier() }}>Utiliser une base existante</button>
          </div>
          {#if !p.existante}
            <label class="champ">Nom de la nouvelle base <input bind:value={p.nouvelleBase} placeholder={donnees.schema.base || 'ma_base'} /></label>
          {:else if p.moteur === 'SQLITE'}
            <div class="ligne">
              <label class="champ">Fichier SQLite <input bind:value={p.fichierSqlite} oninput={() => (lue = null)} /></label>
              <button onclick={() => parcourir('fichierSqlite', false)}>Parcourir…</button>
            </div>
          {:else}
            <div class="ligne">
              <label class="champ">Base
                <select bind:value={p.baseExistante} onchange={() => (lue = null)} disabled={!bases.length}>
                  {#each bases as b}<option>{b}</option>{/each}
                </select>
              </label>
              <button class="bleu" onclick={voirBases}>Voir les bases</button>
            </div>
          {/if}
        </section>
      {/if}
    {:else if etape === 1}
      {#if !schema.tables.length}
        <section class="bloc"><p>Aucune table pour le moment.</p></section>
      {:else}
        <div class="tables">
          {#each schema.tables as t}
            <article class="bloc"><h3>{t.nom}</h3><p class="aide">{t.colonnes.map((c) => c.nom).join(', ')}</p></article>
          {/each}
        </div>
        {#if schema.relations.length}
          <section class="bloc"><h3>Relations</h3>{#each schema.relations as r}<p>{relation(r)}</p>{/each}</section>
        {/if}
      {/if}
      {#each existante ? (lue?.avertissements ?? []) : [] as a}<p class="alerte">⚠ {a}</p>{/each}
      {#if !existante}<div><button class="bleu" onclick={versTables}>Modifier les tables</button></div>{/if}
    {:else if etape === 2}
      {#if java}
        <section class="bloc"><p>Java simple : classes et console, sans pages de connexion.</p></section>
      {:else}
        <div class="cases">
          <label class="case" class:coche={p.connexion}>
            <input type="checkbox" bind:checked={p.connexion} onchange={() => p.connexion || (p.inscription = false)} />
            <h3>Page de connexion</h3><span>Le site est réservé aux personnes connectées.</span>
          </label>
          <label class="case" class:coche={p.inscription}>
            <input type="checkbox" bind:checked={p.inscription} onchange={() => p.inscription && (p.connexion = true)} />
            <h3>Page d’inscription</h3><span>Chacun peut créer son compte.</span>
          </label>
        </div>
        {#if p.connexion}
          <section class="bloc">
            <h3>Premier compte</h3>
            <p class="aide">{p.inscription ? 'Facultatif : on peut s’inscrire sur le site.' : 'Obligatoire sans page d’inscription.'}</p>
            <div class="ligne">
              <label class="champ">Identifiant <input bind:value={p.compte} /></label>
              <label class="champ">Mot de passe (6 caractères au moins) <input type="password" bind:value={p.compteMotDePasse} /></label>
            </div>
          </section>
        {/if}
      {/if}
    {:else}
      <section class="bloc">
        <dl>
          <dt>Projet</dt><dd>{p.nom || '—'}</dd>
          <dt>Dossier</dt><dd>{p.dossier || '—'}</dd>
          <dt>Technologie</dt><dd>{choisie.nom}</dd>
          {#if !java}
            <dt>Affichage</dt><dd>{[...vuesPhp, ...vuesJava].find(([id]) => id === affichage)[1]}</dd>
            <dt>Base</dt><dd>{moteurs.find((m) => m[0] === p.moteur)[1]} « {nomBase} » ({existante ? 'existante' : 'nouvelle'})</dd>
            <dt>Connexion</dt><dd>{p.connexion ? 'oui' : 'non'}</dd>
            <dt>Inscription</dt><dd>{p.inscription ? 'oui' : 'non'}</dd>
          {/if}
          <dt>Tables</dt><dd>{schema.tables.length}</dd>
        </dl>
        <div><button class="principal" disabled={enCours} onclick={generer}>{enCours ? 'Fabrication en cours…' : 'Générer le projet'}</button></div>
        {#if enCours}<div class="attente"></div>{/if}
      </section>
      {#if journal.length}<pre class:echec={resultat === 'echec'}>{journal.join('\n')}</pre>{/if}
    {/if}

    <footer>
      <button disabled={etape === 0 || enCours} onclick={() => aller(etape - 1)}>← Précédent</button>
      {#if etape < 3}<button class="principal" onclick={() => aller(etape + 1)}>Suivant →</button>{/if}
    </footer>
  </div>

  <Arbre racine={p.nom.trim() || 'mon-projet'} {fichiers} suite={choisie.nom} />
</div>

<style>
  header { position: relative; overflow: hidden; background: var(--bleu); color: var(--creme); padding: 30px 36px; display: flex; align-items: flex-end; gap: 20px; flex-wrap: wrap; margin-bottom: 16px; }
  header > div { flex: 1; position: relative; z-index: 1; }
  h1 { font-size: 52px; letter-spacing: -.045em; }
  header p { font-size: 18px; margin-top: 8px; }
  ol { display: flex; gap: 8px; list-style: none; position: relative; z-index: 1; }
  ol button { width: 42px; height: 42px; padding: 0; border-color: rgba(255, 250, 238, .5); color: var(--creme); }
  ol .fait button { background: var(--citron); border-color: var(--citron); color: var(--nuit); }
  .filigrane { position: absolute; right: 190px; top: -40px; opacity: .22; }
  .colonnes { display: grid; grid-template-columns: minmax(0, 1fr) 270px; gap: 16px; align-items: start; }
  .principal-col { display: flex; flex-direction: column; gap: 16px; }
  .technos { display: grid; grid-template-columns: repeat(auto-fit, minmax(126px, 1fr)); gap: 10px; }
  .technos button { display: flex; flex-direction: column; justify-content: flex-end; gap: 6px; text-align: left; min-height: 112px; padding: 18px; background: var(--surface); border-color: transparent; }
  .technos strong { font-size: 18px; }
  .technos small { font: 500 14px 'Urbanist', sans-serif; }
  .technos button[aria-checked='true'] { background: var(--couleur); color: var(--nuit); }
  .tables { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 10px; }
  .alerte { background: var(--jaune); color: var(--nuit); padding: 12px 18px; }
  .cases { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 12px; }
  .case { display: flex; flex-direction: column; gap: 10px; background: var(--surface); padding: 26px; cursor: pointer; }
  .case.coche { background: var(--citron); color: var(--nuit); }
  dl { display: grid; grid-template-columns: auto 1fr; gap: 6px 24px; }
  dt { color: var(--doux); } dd { font-weight: 700; word-break: break-word; }
  .attente { height: 10px; background: linear-gradient(90deg, var(--ligne) 30%, var(--bleu) 50%, var(--ligne) 70%) 0 0 / 300% 100%; animation: defile 1.4s linear infinite; }
  @keyframes defile { from { background-position: 100% 0; } to { background-position: 0 0; } }
  pre.echec { border: 3px solid var(--corail); }
  footer { display: flex; justify-content: space-between; }
  @media (max-width: 1100px) { .colonnes { grid-template-columns: 1fr; } }
</style>
