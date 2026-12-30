<p><a class="bouton" href="<?= '/' . $route . '/nouveau' ?>">Ajouter</a></p>
<table>
    <tr>
        <th>id</th>
        <?php foreach (array_keys($champs) as $nom): ?><th><?= e($nom) ?></th><?php endforeach ?>
        <th>Actions</th>
    </tr>
    <?php foreach ($lignes as $ligne): ?>
        <tr>
            <td><?= e($ligne['id']) ?></td>
            <?php foreach ($champs as $nom => $champ): ?>
                <?php $v = $ligne[$nom] ?>
                <td><?php
                    if ($champ['type'] === 'booleen') {
                        echo $v ? 'oui' : 'non';
                    } elseif ($champ['type'] === 'choix') {
                        echo e($choix[$nom][$v] ?? '');
                    } else {
                        echo e($v ?? '');
                    }
                ?></td>
            <?php endforeach ?>
            <td>
                <a href="<?= '/' . $route . '/' . $ligne['id'] . '/modifier' ?>">Modifier</a>
                <form class="ligne" method="post" action="<?= '/' . $route . '/' . $ligne['id'] . '/supprimer' ?>"
                      onsubmit="return confirm('Supprimer cette ligne ?')">
                    <?= csrf() ?>
                    <button>Supprimer</button>
                </form>
            </td>
        </tr>
    <?php endforeach ?>
</table>
<?php if ($lignes === []): ?><p>Aucune ligne pour le moment.</p><?php endif ?>
<?php for ($i = 1; $pages > 1 && $i <= $pages; $i++): ?>
    <a href="/<?= e($route) ?>?page=<?= $i ?>"><?= $i === $page ? "<b>$i</b>" : $i ?></a>
<?php endfor ?>
