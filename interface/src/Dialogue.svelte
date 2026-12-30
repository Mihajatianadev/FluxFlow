<script>
  import { boite } from './dialogue.svelte.js'
  let element
  $effect(() => {
    if (boite.actuelle && !element.open) element.showModal()
    else if (!boite.actuelle && element.open) element.close()
  })
</script>

<dialog bind:this={element} oncancel={(e) => { e.preventDefault(); boite.actuelle?.fin(false) }}>
  {#if boite.actuelle}
    <h2>{boite.actuelle.titre}</h2>
    {#if boite.actuelle.texte}<p>{boite.actuelle.texte}</p>{/if}
    {#if boite.actuelle.code}<pre>{boite.actuelle.code}</pre>{/if}
    <div>
      {#if boite.actuelle.annuler}<button onclick={() => boite.actuelle.fin(false)}>Annuler</button>{/if}
      <button class="principal" onclick={() => boite.actuelle.fin(true)}>{boite.actuelle.ok}</button>
    </div>
  {/if}
</dialog>

<style>
  dialog { margin: auto; border: 0; padding: 28px; background: var(--fond); color: var(--texte); width: min(680px, 92vw); max-height: 86vh; }
  dialog[open] { display: flex; flex-direction: column; gap: 18px; }
  dialog::backdrop { background: rgba(14, 19, 48, .6); }
  p { white-space: pre-line; }
  pre { min-height: 0; }
  div { display: flex; justify-content: flex-end; gap: 10px; }
</style>
