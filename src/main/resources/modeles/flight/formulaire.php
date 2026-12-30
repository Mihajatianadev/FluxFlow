<?php foreach ($erreurs as $erreur): ?><p class="erreur"><?= e($erreur) ?></p><?php endforeach ?>
<form method="post" action="<?= '/' . ($id === null ? $route : $route . '/' . $id) ?>">
    <?= csrf() ?>
    <?php foreach ($champs as $nom => $champ): ?>
        <?php $v = (string) ($valeurs[$nom] ?? ''); $requis = $champ['obligatoire'] ? 'required' : ''; ?>
        <label for="<?= e($nom) ?>"><?= e($nom) ?></label>
        <?php if ($champ['type'] === 'booleen'): ?>
            <input type="checkbox" id="<?= e($nom) ?>" name="<?= e($nom) ?>" value="1" <?= $v === '1' ? 'checked' : '' ?>>
        <?php elseif ($champ['type'] === 'long'): ?>
            <textarea id="<?= e($nom) ?>" name="<?= e($nom) ?>" rows="5" <?= $requis ?>><?= e($v) ?></textarea>
        <?php elseif ($champ['type'] === 'choix'): ?>
            <select id="<?= e($nom) ?>" name="<?= e($nom) ?>" <?= $requis ?>>
                <option value="">— choisir —</option>
                <?php foreach ($choix[$nom] as $cle => $texte): ?>
                    <option value="<?= e($cle) ?>" <?= $v === (string) $cle ? 'selected' : '' ?>><?= e($texte) ?></option>
                <?php endforeach ?>
            </select>
        <?php else: ?>
            <?php
                $type = ['entier' => 'number', 'date' => 'date', 'dateheure' => 'datetime-local'][$champ['type']] ?? 'text';
                if ($champ['type'] === 'dateheure') {
                    $v = substr(str_replace(' ', 'T', $v), 0, 16);
                }
            ?>
            <input type="<?= $type ?>" id="<?= e($nom) ?>" name="<?= e($nom) ?>" value="<?= e($v) ?>" <?= $requis ?>>
        <?php endif ?>
    <?php endforeach ?>

    <?php foreach (array_keys($liens) as $nom): ?>
        <fieldset>
            <legend><?= e(substr($nom, 6)) ?></legend>
            <?php foreach ($choix[$nom] as $cle => $texte): ?>
                <label><input type="checkbox" name="<?= e($nom) ?>[]" value="<?= e($cle) ?>"
                    <?= in_array((string) $cle, array_map('strval', $valeurs[$nom] ?? []), true) ? 'checked' : '' ?>>
                    <?= e($texte) ?></label>
            <?php endforeach ?>
            <?php if ($choix[$nom] === []): ?><p>Aucune ligne à lier pour le moment.</p><?php endif ?>
        </fieldset>
    <?php endforeach ?>

    <p><button>Enregistrer</button> <a href="/<?= e($route) ?>">Annuler</a></p>
</form>
