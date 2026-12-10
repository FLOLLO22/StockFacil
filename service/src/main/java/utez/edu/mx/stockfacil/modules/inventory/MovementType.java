package utez.edu.mx.stockfacil.modules.inventory;

/** INITIAL: existencia al crear el producto; ENTRY: compra/entrada; EXIT: salida manual (merma, ajuste); SALE: venta. */
public enum MovementType {
    INITIAL, ENTRY, EXIT, SALE
}
