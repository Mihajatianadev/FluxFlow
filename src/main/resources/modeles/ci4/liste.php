<?= $this->setData(['titre' => $route])->extend('layout') ?>
<?= $this->section('contenu') ?>
<p><a class="bouton" href="<?= site_url($route . '/nouveau') ?>">Ajouter</a></p>
<table>
    <tr>
        <th>id</th>
        <?php foreach (array_keys($champs) as $nom): ?><th><?= esc($nom) ?></th><?php endforeach ?>
        <th>Actions</th>
    </tr>
    <?php foreach ($lignes as $ligne): ?>
        <tr>
            <td><?= esc($ligne['id']) ?></td>
            <?php foreach ($champs as $nom => $champ): ?>
                <?php $v = $ligne[$nom] ?>
                <td><?php
                    if ($champ['type'] === 'booleen') {
                        echo $v ? 'oui' : 'non';
                    } elseif ($champ['type'] === 'choix') {
                        echo esc($choix[$nom][$v] ?? '');
                    } else {
                        echo esc($v ?? '');
                    }
                ?></td>
            <?php endforeach ?>
            <td>
                <a href="<?= site_url($route . '/' . $ligne['id'] . '/modifier') ?>">Modifier</a>
                <form class="ligne" method="post" action="<?= site_url($route . '/' . $ligne['id'] . '/supprimer') ?>"
                      onsubmit="return confirm('Supprimer cette ligne ?')">
                    <?= csrf_field() ?>
                    <button>Supprimer</button>
                </form>
            </td>
        </tr>
    <?php endforeach ?>
</table>
<?php if ($lignes === []): ?><p>Aucune ligne pour le moment.</p><?php endif ?>
<?= $pager->links() ?>
<?= $this->endSection() ?>
