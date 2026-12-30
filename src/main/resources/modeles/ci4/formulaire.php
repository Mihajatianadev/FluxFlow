<?= $this->setData(['titre' => ($id === null ? 'Ajouter : ' : 'Modifier : ') . $route])->extend('layout') ?>
<?= $this->section('contenu') ?>
<?php foreach ($erreurs as $erreur): ?><p class="erreur"><?= esc($erreur) ?></p><?php endforeach ?>
<form method="post" action="<?= site_url($id === null ? $route : $route . '/' . $id) ?>">
    <?= csrf_field() ?>
    <?php foreach ($champs as $nom => $champ): ?>
        <?php $v = (string) ($valeurs[$nom] ?? ''); $requis = $champ['obligatoire'] ? 'required' : ''; ?>
        <label for="<?= esc($nom, 'attr') ?>"><?= esc($nom) ?></label>
        <?php if ($champ['type'] === 'booleen'): ?>
            <input type="checkbox" id="<?= esc($nom, 'attr') ?>" name="<?= esc($nom, 'attr') ?>" value="1" <?= $v === '1' ? 'checked' : '' ?>>
        <?php elseif ($champ['type'] === 'long'): ?>
            <textarea id="<?= esc($nom, 'attr') ?>" name="<?= esc($nom, 'attr') ?>" rows="5" <?= $requis ?>><?= esc($v) ?></textarea>
        <?php elseif ($champ['type'] === 'choix'): ?>
            <select id="<?= esc($nom, 'attr') ?>" name="<?= esc($nom, 'attr') ?>" <?= $requis ?>>
                <option value="">— choisir —</option>
                <?php foreach ($choix[$nom] as $cle => $texte): ?>
                    <option value="<?= esc($cle, 'attr') ?>" <?= $v === (string) $cle ? 'selected' : '' ?>><?= esc($texte) ?></option>
                <?php endforeach ?>
            </select>
        <?php else: ?>
            <?php
                $type = ['entier' => 'number', 'date' => 'date', 'dateheure' => 'datetime-local'][$champ['type']] ?? 'text';
                if ($champ['type'] === 'dateheure') {
                    $v = substr(str_replace(' ', 'T', $v), 0, 16);
                }
            ?>
            <input type="<?= $type ?>" id="<?= esc($nom, 'attr') ?>" name="<?= esc($nom, 'attr') ?>" value="<?= esc($v, 'attr') ?>" <?= $requis ?>>
        <?php endif ?>
    <?php endforeach ?>

    <?php foreach (array_keys($liens) as $nom): ?>
        <fieldset>
            <legend><?= esc(substr($nom, 6)) ?></legend>
            <?php foreach ($choix[$nom] as $cle => $texte): ?>
                <label><input type="checkbox" name="<?= esc($nom, 'attr') ?>[]" value="<?= esc($cle, 'attr') ?>"
                    <?= in_array((string) $cle, array_map('strval', $valeurs[$nom] ?? []), true) ? 'checked' : '' ?>>
                    <?= esc($texte) ?></label>
            <?php endforeach ?>
            <?php if ($choix[$nom] === []): ?><p>Aucune ligne à lier pour le moment.</p><?php endif ?>
        </fieldset>
    <?php endforeach ?>

    <p><button>Enregistrer</button> <a href="<?= site_url($route) ?>">Annuler</a></p>
</form>
<?= $this->endSection() ?>
