<ul>
    <?php foreach (require dirname(__DIR__) . '/menu.php' as $table): ?>
        <li><a href="/<?= e($table) ?>"><?= e($table) ?></a></li>
    <?php endforeach ?>
</ul>
