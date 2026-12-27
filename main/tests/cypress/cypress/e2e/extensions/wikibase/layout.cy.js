describe(__filename, function () {
  it('Ensure the wikibase extension is loaded by default', function () {
    cy.loadAndVisitProject('food.mini');
    cy.get('#extension-bar-menu-container').should('to.contain', 'Wikibase');
    cy.get('#extension-bar-menu-container').should('to.contain', 'Wikibase').click();

    // we do only one assertion to ensure the menu appear properly
    cy.get('.menu-container').should('to.contain', 'Manage Wikibase instances');
  });

  it('Links to the Wikidata mass-editing policy before uploading edits', function () {
    cy.intercept('GET', '**/command/wikidata/login?*', { logged_in: true, username: 'Example' });
    cy.intercept('POST', '**/command/wikidata/preview-wikibase-schema?*', { edit_count: 3, warnings: [] });
    cy.loadAndVisitProject('food.mini');
    cy.get('#extension-bar-menu-container').contains('Wikibase').click();
    cy.get('.menu-container a').contains('Upload edits to Wikibase').click();

    cy.get('[bind="reviewYourEdits"]')
      .should('contain.text', '3 edits')
      .within(() => {
        cy.contains('a', 'mass-editing policy')
          .should('be.visible')
          .and('have.attr', 'href', 'https://www.wikidata.org/wiki/Wikidata:Mass-editing_policy');
      });
  });
});
