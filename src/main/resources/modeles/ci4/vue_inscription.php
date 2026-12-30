<?= $this->setData(['titre' => 'Inscription'])->extend('layout') ?>
<?= $this->section('contenu') ?>
<?php foreach ($erreurs as $erreur): ?><p class="erreur"><?= esc($erreur) ?></p><?php endforeach ?>
<form method="post" action="<?= site_url('inscription') ?>">
    <?= csrf_field() ?>
    <label for="identifiant">Identifiant</label>
    <input id="identifiant" name="identifiant" value="<?= esc($identifiant, 'attr') ?>" required autofocus>
    <label for="mot_de_passe">Mot de passe (6 caractères au moins)</label>
    <input type="password" id="mot_de_passe" name="mot_de_passe" required>
    <label for="confirmation">Confirmer le mot de passe</label>
    <input type="password" id="confirmation" name="confirmation" required>
    <p><button>Créer mon compte</button> <a href="<?= site_url('connexion') ?>">J'ai déjà un compte</a></p>
</form>
<?= $this->endSection() ?>
