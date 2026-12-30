<?= $this->setData(['titre' => 'Accueil'])->extend('layout') ?>
<?= $this->section('contenu') ?>
<ul>
    <?php foreach (config('Menu')->tables as $table): ?>
        <li><a href="<?= site_url($table) ?>"><?= esc($table) ?></a></li>
    <?php endforeach ?>
</ul>
<?= $this->endSection() ?>
